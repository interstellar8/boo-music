[app]

title = Boo Player Pro
package.name = booplayerpro
package.domain = org.booplayer

source.dir = .
source.include_exts = py,png,jpg,kv,atlas,json

version = 1.0.0

requirements = python3,kivy==2.3.0,pyjnius,android

orientation = portrait
fullscreen = 0

android.permissions = READ_EXTERNAL_STORAGE,READ_MEDIA_AUDIO,WRITE_EXTERNAL_STORAGE,WAKE_LOCK,FOREGROUND_SERVICE

android.api = 33
android.minapi = 26
android.sdk = 33
android.ndk = 25b
android.build_tools_version = 33.0.2

android.accept_sdk_license = True

[buildozer]

log_level = 2
warn_on_root = 1
 
