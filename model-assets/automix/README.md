# Optional Automix models

These ONNX weights are kept outside `app/src/main/assets` so release APKs do not include them. Standard can download them into its private app storage. Any edition can also open a seekable local file selected in Settings; selecting an external file does not copy it into the app.

| File | Size | SHA-256 | Model/license |
| --- | ---: | --- | --- |
| `beat_this_int8.onnx` | 4,533,252 bytes | `9dc29f1fcd713d18f48a2755109fce01429ba6d1639607af8ae5c7449b47070f` | Beat This! (CPJKU), MIT |
| `vocals_umxhq_int8.onnx` | 9,054,206 bytes | `a2be987b55a29bc149d3a6ae99b08175d81f85ee292a8ea21f96c3a473bc94cb` | Open-Unmix vocals target, MIT weights |

The app verifies the expected size and SHA-256 for app-managed downloads. External files are checked for the expected size and then validated by ONNX Runtime when opened. Inference runs locally.
