# Native ONNX Runtime constructs these Java values by name. Native method
# declarations and their descriptor classes are covered by the AGP defaults.
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.MapInfo { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.NodeInfo { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OnnxMap { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OnnxModelMetadata { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OnnxSequence { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OnnxSparseTensor { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OnnxTensor { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.OrtException { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.SequenceInfo { <init>(...); }
-keep,allowoptimization,includedescriptorclasses class ai.onnxruntime.TensorInfo { <init>(...); }
-keep,allowoptimization interface ai.onnxruntime.OnnxValue
