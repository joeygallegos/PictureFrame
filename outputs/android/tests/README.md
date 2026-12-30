# Offline hardware playback test

Use a new test album or a spare frame for the three-image assertions. The verifier expects the synthetic fixtures.

1. Install the app using [INSTALL.md](../../INSTALL.md). Generate fixtures with Python and Pillow from the `outputs` directory.

   ```powershell
   python .\android\tests\make-frame-fixtures.py ..\work\frame-fixtures
   ```

2. Copy the four fixtures to a new subfolder under the frame's Downloads using USB. Open that folder in **Library → Add photos** and select all four. The app should import three valid photos and skip the invalid file.
3. Move only the test source subfolder to a different location. Disable Wi-Fi on the frame and verify Android reports no active default network. Force-stop the app and start it again through ADB. Wake the display first if the device is sleeping.
4. On the PC, run the pixel verifier using the PowerShell variables from the installation steps.

   ```powershell
   python .\android\tests\check-frame-fades.py $frameAdb $frameSerial ..\work\offline-playback
   ```

The verifier captures the 1280 × 800 display over USB and checks three rendered colors, the return to the first slide, intermediate pixels during both fades, portrait letterboxing, and the marker in the EXIF-rotated image. It saves a settled screenshot for each fixture. There is no network access in this test.
