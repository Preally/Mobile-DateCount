# Year Grid · นับวัน (Android Live Wallpaper + Mobile PWA)

repo นี้รวมทั้ง 2 เวอร์ชันสำหรับมือถือ Android (ใช้ฐานโค้ดและดีไซน์โทนดำ–เขียว–เหลืองเดียวกัน):

## 1. Android Live Wallpaper (`.apk`) — แปะเป็นพื้นหลังหน้า Home / Lock Screen

Native Kotlin `WallpaperService` + `Canvas` (เบาเครื่อง, ออฟไลน์ 100%, หยุดนับอัตโนมัติเมื่อปิดหน้าจอ)

### วิธีดาวน์โหลดและติดตั้ง
1. ไปที่หน้า **Releases** ของ repo นี้: https://github.com/Preally/Mobile-DateCount/releases/tag/latest
2. ดาวน์โหลดไฟล์ **`YearGridWallpaper.apk`** ลงมือถือ Android (8.0+)
3. แตะเปิดไฟล์เพื่อติดตั้ง *(หากขึ้นเตือนจากแหล่งที่ไม่รู้จัก ให้กดอนุญาต "Install unknown apps" สำหรับเบราว์เซอร์)*
4. เปิดแอป **Year Grid** → กดปุ่ม **"ตั้งเป็น Live Wallpaper"** → เลือก **หน้าหลัก** หรือ **หน้าหลักและหน้าจอล็อก**

> หมายเหตุ: APK ถูกคอมไพล์อัตโนมัติผ่าน GitHub Actions ([build-apk.yml](.github/workflows/build-apk.yml)) และเป็นแบบ debug-signed สำหรับติดตั้งใช้ส่วนตัว

---

## 2. Mobile PWA (เปิดผ่านเบราว์เซอร์ / ติดตั้งไอคอนหน้าโฮม)

- เปิดลิงก์ **https://preally.github.io/Mobile-DateCount/** บนมือถือ Android (Chrome)
- แตะเมนู **⋮ → Add to Home screen / Install app**
- ใช้งานได้แบบออฟไลน์ผ่าน Service Worker (`sw.js`) พร้อมปุ่มพระอาทิตย์สำหรับเปิดหน้าจอค้างไว้ (Screen Wake Lock)
