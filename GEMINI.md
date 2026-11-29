# Gallery Build \& Deploy

selalu gunakan strategi hemat token.
jangan cek pake timer, pake triger saja

## Strategi Hemat Token

* Edit langsung tanpa baca ulang file yang strukturnya sudah diketahui
* Jangan poll status build — tunggu trigger otomatis dari sistem
* Jangan re-summarize hasil yang sudah jelas
* Baca hanya baris/fungsi yang relevan, bukan keseluruhan file

## Build. timeout 30 menit

./gradlew :app:assembleDebug --parallel --build-cache

* Dilarang clean build kecuali diminta.

## Deploy via adb usb ke redmi. jika ga bisa maka pake tailscale

adb connect redmi-note-12-pro:5555
adb -s redmi-note-12-pro:5555 install --fastdeploy -r app/build/outputs/apk/debug/app-debug.apk
adb -s redmi-note-12-pro:5555 shell am start -n com.dan.deviceinfo/com.dan.deviceinfo.MainActivity

