# 肥吉雷霆戰機 V30 原生豪華版

這一版已不再使用 HTML/WebView，而是 Android 原生 Java `SurfaceView` 遊戲迴圈。

## 內容
- 5 張 1080×1920 關卡背景
- 5 台 PNG 肥吉戰機
- 2 種敵機與 5 隻 Boss
- 5 首 WAV 背景音樂
- 射擊、爆炸、受傷、升級、Boss 警報音效
- 原生觸控移動與 60 FPS 遊戲迴圈
- 5 關、5 台戰機、升級、金幣、解鎖、Boss、Combo
- GitHub Actions Debug APK
- Codemagic Debug APK 與正式 AAB

## Codemagic
將整個專案內容上傳 GitHub 根目錄，再連接 Codemagic。
先執行 `BFJ V30 Native Debug APK` 測試。
正式上架需要在變數群組 `keystore_credentials` 設定：
- CM_KEYSTORE
- CM_KEYSTORE_PASSWORD
- CM_KEY_ALIAS
- CM_KEY_PASSWORD
