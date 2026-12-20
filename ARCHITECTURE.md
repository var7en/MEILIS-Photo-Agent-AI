# Architecture

Android Views → Main.java → ChatPlanner / Agent → Media, Portrait or JNI → application files and Android document picker.

- Media handles local edits, still exports, GIF and the Android H.264 encoder.
- Portrait runs the built-in MODNet graph on CPU. Language and bridge.cpp call separate ARM64 libraries for Qwen and diffusion.
- The registry stores file sizes, revisions and SHA-256. Transfer checks range responses and validates complete files before publication to a runtime.
- ApiClient is optional. Photo bytes are not passed to that client.
