# 時速表 App

用手機 GPS 顯示目前移動速度（公里/小時）、最高速度、GPS 精度。開著時螢幕不會自動關。

## 取得 APK（用手機也能完成）
1. 在 GitHub 建一個新 repo（例如 `speedometer`）。
2. 把這個資料夾裡所有檔案上傳進去（包含 `.github/workflows/build.yml`）。
3. 到 repo 的 **Actions** 分頁，等「Build APK」跑完（約 3–5 分鐘，綠色勾勾）。
4. 點進那次執行，最下面 **Artifacts** 下載 `speedometer-apk`，解壓得到 `app-debug.apk`。
5. 手機安裝（允許「安裝未知來源應用程式」），開啟後允許「精確位置」。

## 注意
- 需在戶外或窗邊，GPS 才收得到；剛開啟可能要等 10–30 秒定位。
- 低於 1.5 km/h 會顯示 0，避免靜止時 GPS 飄移。
