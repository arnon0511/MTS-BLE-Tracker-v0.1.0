# MTS BLE Tracker Android v0.1.0

แอปทดลองรับสัญญาณ BLE จาก ESP32 ที่ Broadcast ชื่อ `MTS-TAG-001`

## สิ่งที่แอปแสดง
- ชื่อ Tag
- RSSI ปัจจุบัน (dBm)
- ค่าเฉลี่ย RSSI สูงสุด 10 ครั้งล่าสุด
- ระดับสัญญาณแบบง่าย
- เวลาที่พบ Tag ล่าสุด

## การทดสอบ
1. Upload `BLE_Tag_Test_001.ino` ลง ESP32-035
2. เปิด Bluetooth บน Android
3. ติดตั้ง APK
4. อนุญาต Nearby devices และ Location
5. กด `เริ่มค้นหา`
6. ตรวจว่าเห็น `MTS-TAG-001`
7. จด RSSI ที่ระยะ 1 / 3 / 5 เมตร
8. ทดลองวาง Tag ที่ Rack ชั้น 1 / 2 / 3

> RSSI ในเวอร์ชันนี้ใช้เปรียบเทียบความแรงสัญญาณ ไม่ใช่ระยะจริง

## Build APK ด้วย GitHub Actions
Upload source ทั้งหมดขึ้น GitHub repository แล้วเปิดแท็บ Actions
เลือก `Build MTS BLE Tracker APK` > `Run workflow`
Artifact จะชื่อ `MTS-BLE-Tracker-v0.1.0`
