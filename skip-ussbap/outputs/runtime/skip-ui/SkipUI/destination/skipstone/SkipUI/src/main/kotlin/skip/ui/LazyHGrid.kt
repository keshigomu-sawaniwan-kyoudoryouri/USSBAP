package skip.ui

import skip.lib.*
import skip.lib.Array
import skip.lib.Set

// Copyright 2023–2026 Skip
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@androidx.annotation.Keep
class LazyHGrid: View, Renderable, skip.lib.SwiftProjecting {
    internal val rows: Array<GridItem>
    internal val alignment: VerticalAlignment
    internal val spacing: Double?
    internal val content: ComposeBuilder

    constructor(rows: Array<GridItem>, alignment: VerticalAlignment = VerticalAlignment.center, spacing: Double? = null, pinnedViews: PinnedScrollableViews = PinnedScrollableViews.of(), content: () -> View) {
        this.rows = rows.sref()
        this.alignment = alignment
        this.spacing = spacing
        this.content = ComposeBuilder.from(content)
    }

    constructor(rows: Array<GridItem>, alignmentKey: String, spacing: Double?, bridgedPinnedViews: Int, bridgedContent: View) {
        this.rows = rows.sref()
        this.alignment = VerticalAlignment(key = alignmentKey)
        this.spacing = spacing
        this.content = ComposeBuilder.from { -> bridgedContent }
        // Note: `bridgedPinnedViews` is ignored
    }

    @Composable
    override fun Render(context: ComposeContext) {
        // Let any parent scroll view know about our builtin scrolling. If there is a parent scroll
        // view that didn't already know, abort and wait for recompose to avoid fatal nested scroll error
        PreferenceValues.shared.contribute(context = context, key = BuiltinScrollAxisSetPreferenceKey::class, value = Axis.Set.horizontal)
        if (EnvironmentValues.shared._scrollAxes.contains(Axis.Set.horizontal)) {
            return
        }

        val (gridCells, cellAlignment, verticalSpacing) = GridItem.asGridCells(items = rows)
        val boxAlignment = (cellAlignment?.asComposeAlignment() ?: androidx.compose.ui.Alignment.Center).sref()
        val verticalArrangement = Arrangement.spacedBy((verticalSpacing ?: 8.0).dp, alignment = alignment.asComposeAlignment())
        val horizontalArrangement = Arrangement.spacedBy((spacing ?: 8.0).dp)
        val isScrollEnabled = EnvironmentValues.shared._scrollViewAxes.contains(Axis.Set.horizontal)
        val scrollAxes: Axis.Set = (if (isScrollEnabled) Axis.Set.horizontal else Axis.Set.of()).sref()
        val scrollTargetBehavior = EnvironmentValues.shared._scrollTargetBehavior.sref()

        val renderables = content.EvaluateLazyItems(level = 0, context = context)
        val itemCollector = remember { -> mutableStateOf(LazyItemCollector()) }
        ComposeContainer(axis = Axis.horizontal, scrollAxes = scrollAxes, modifier = context.modifier, fillWidth = true) { modifier ->
            // Integrate with our scroll-to-top and ScrollViewReader
            val gridState = rememberLazyGridState()
            val flingBehavior = if (scrollTargetBehavior is ViewAlignedScrollTargetBehavior) rememberSnapFlingBehavior(gridState, SnapPosition.Start) else ScrollableDefaults.flingBehavior()
            val coroutineScope = rememberCoroutineScope()
            val scrollToID = ScrollToIDAction(key = gridState) { id, anchor ->
                itemCollector.value.index(for_ = id)?.let { itemIndex ->
                    coroutineScope.launch { ->
                        if (Animation.isInWithAnimation) {
                            gridState.animateScrollToItem(itemIndex)
                        } else {
                            gridState.scrollToItem(itemIndex)
                        }
                    }
                }
            }
            PreferenceValues.shared.contribute(context = context, key = ScrollToIDPreferenceKey::class, value = scrollToID)

            // Observe scroll position changes and contribute them via preferences
            ContributeScrollPosition(context = context, scrollState = gridState, itemCollector = itemCollector.value) { -> gridState.firstVisibleItemIndex }

            EnvironmentValues.shared.setValues(l@{ it ->
                it.set_scrollTargetBehavior(null)
                return@l ComposeResult.ok
            }, in_ = { ->
                // Combine contentPadding with contentMargins additively
                var contentPadding = EnvironmentValues.shared._contentPadding.asPaddingValues()
                EnvironmentValues.shared._contentMargins?.asComposePaddingValues(for_ = ContentMarginPlacement.automatic)?.let { contentMargins ->
                    contentPadding = contentPadding.adding(contentMargins)
                }
                EnvironmentValues.shared.setValues(l@{ it ->
                    it.set_contentPadding(EdgeInsets())
                    return@l ComposeResult.ok
                }, in_ = { ->
                    LazyHorizontalGrid(state = gridState, modifier = modifier, rows = gridCells, horizontalArrangement = horizontalArrangement, verticalArrangement = verticalArrangement, contentPadding = contentPadding, userScrollEnabled = isScrollEnabled, flingBehavior = flingBehavior) { ->
                        itemCollector.value.initialize(startItemIndex = 0, item = { renderable, _ ->
                            item { ->
                                Box(contentAlignment = boxAlignment) { -> renderable.Render(context = context.content(scope = this)) }
                            }
                        }, indexedItems = { range, identifier, _, _, _, _, factory ->
                            val count = (range.endExclusive - range.start).sref()
                            val key: ((Int) -> String)? = if (identifier == null) null else { it -> composeBundleString(for_ = identifier!!(it + range.start)) }
                            items(count = count, key = key) { index ->
                                Box(contentAlignment = boxAlignment) { ->
                                    val scopedContext = context.content(scope = this)
                                    factory(index + range.start, scopedContext).Render(context = scopedContext)
                                }
                            }
                        }, objectItems = { objects, identifier, _, _, _, _, factory ->
                            val key: (Int) -> String = { it -> composeBundleString(for_ = identifier(objects[it])) }
                            items(count = objects.count, key = key) { index ->
                                val scopedContext = context.content(scope = this)
                                Box(contentAlignment = boxAlignment) { -> factory(objects[index], scopedContext).Render(context = scopedContext) }
                            }
                        }, objectBindingItems = { objectsBinding, identifier, _, _, _, _, _, factory ->
                            val key: (Int) -> String = { it -> composeBundleString(for_ = identifier(objectsBinding.wrappedValue[it])) }
                            items(count = objectsBinding.wrappedValue.count, key = key) { index ->
                                val scopedContext = context.content(scope = this)
                                Box(contentAlignment = boxAlignment) { -> factory(objectsBinding, index, scopedContext).Render(context = scopedContext) }
                            }
                        }, sectionHeader = l@{ content, _ ->
                            for (renderable in content.sref()) {
                                item(span = { -> GridItemSpan(maxLineSpan) }) { ->
                                    Box(contentAlignment = androidx.compose.ui.Alignment.Center) { -> renderable.Render(context = context.content(scope = this)) }
                                }
                            }
                            return@l max(1, content.size)
                        }, sectionFooter = l@{ content, _, _ ->
                            for (renderable in content.sref()) {
                                item(span = { -> GridItemSpan(maxLineSpan) }) { ->
                                    Box(contentAlignment = androidx.compose.ui.Alignment.Center) { -> renderable.Render(context = context.content(scope = this)) }
                                }
                            }
                            return@l max(1, content.size)
                        })
                        for (renderable in renderables.sref()) {
                            val matchtarget_0 = renderable as? LazyItemFactory
                            if (matchtarget_0 != null) {
                                val factory = matchtarget_0
                                if (factory.shouldProduceLazyItems()) {
                                    factory.produceLazyItems(collector = itemCollector.value, modifiers = listOf(), level = 0)
                                } else {
                                    itemCollector.value.item(renderable, 0)
                                }
                            } else {
                                itemCollector.value.item(renderable, 0)
                            }
                        }
                    }
                })
            })
        }
    }

    override fun Swift_projection(options: Int): () -> Any = Swift_projectionImpl(options)
    private external fun Swift_projectionImpl(options: Int): () -> Any

    @androidx.annotation.Keep
    companion object {
    }
}

