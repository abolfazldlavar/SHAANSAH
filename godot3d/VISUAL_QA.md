# Visual QA preview

The Android workflow now captures a rendered 1280x720 frame using Godot's Compatibility renderer under Xvfb after importing the project. The image is uploaded as the `Shahanshah-rendered-preview` artifact, separately from the APK. This is a rendered CI preview, not a substitute for testing touch interaction on a physical Android device.
