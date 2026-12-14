# Optional Automix models

These weights live outside `app/src/main/assets`, so they are not packaged into Standard or NoInternet APKs. Standard can download them into app-private storage. Any edition can select a seekable local file through Android's file picker; the app keeps a read grant and opens the file in place instead of copying it.

| File | Size | SHA-256 | Model/license |
| --- | ---: | --- | --- |
| `beat_this_int8.onnx` | 4,533,252 bytes | `9dc29f1fcd713d18f48a2755109fce01429ba6d1639607af8ae5c7449b47070f` | Beat This! (CPJKU), MIT |
| `vocals_umxhq_int8.onnx` | 9,054,206 bytes | `a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb` | Open-Unmix vocals target; weights MIT |

Browser downloads use the direct file links in the application settings. App-managed downloads verify exact length and SHA-256 before making the model available. External Automix files receive the same checks before selection, and ONNX Runtime validates them again when a session is created. Inference remains on-device.
