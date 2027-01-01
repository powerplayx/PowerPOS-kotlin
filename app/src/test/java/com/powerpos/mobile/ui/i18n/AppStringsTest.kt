package com.powerpos.mobile.ui.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStringsTest {
    private val english = AppStrings(AppLanguage.EN)
    private val thai = AppStrings(AppLanguage.TH)

    @Test
    fun englishLeavesLabelsAndMessagesUnchanged() {
        assertEquals("Import folder", english.t("Import folder"))
        assertEquals("Export brochure", english.t("Export brochure"))
        assertEquals("Copy receipt", english.t("Copy receipt"))
        assertEquals("Pre-sale bill", english.t("Pre-sale bill"))
        assertEquals("27 products · 16 active add-ons", english.t("27 products · 16 active add-ons"))
        assertEquals("Sale POWERPOS-270101-0001 completed.", english.t("Sale POWERPOS-270101-0001 completed."))
        assertEquals("Pad Thai", english.t("Pad Thai"))
    }

    @Test
    fun thaiTranslatesNavigationAndCoreActions() {
        assertEquals("หน้าขาย", thai.t("Point of Sale"))
        assertEquals("สินค้าและส่วนเสริม", thai.t("Products & add-ons"))
        assertEquals("นำเข้าโฟลเดอร์", thai.t("Import folder"))
        assertEquals("ส่งออกโบรชัวร์", thai.t("Export brochure"))
        assertEquals("เพิ่มสินค้าอย่างน้อยหนึ่งรายการก่อนส่งออกโบรชัวร์", thai.t("Add at least one product before exporting a brochure."))
        assertEquals("ไม่สามารถสร้างโบรชัวร์ได้", thai.t("The brochure could not be created."))
        assertEquals("ไม่มีแอปสำหรับแชร์โบรชัวร์", thai.t("No app is available to share the brochure."))
        assertEquals("ตั้งค่าร้าน", thai.t("Shop settings"))
        assertEquals("เข้าสู่ระบบ", thai.t("Sign in"))
        assertEquals("ยกเลิก", thai.t("Cancel"))
        assertEquals("บันทึกการเปลี่ยนแปลง", thai.t("Save changes"))
        assertEquals("คัดลอกใบเสร็จ", thai.t("Copy receipt"))
        assertEquals("คัดลอกใบเสร็จแล้ว", thai.t("Receipt copied."))
        assertEquals("วันที่เริ่มต้น", thai.t("From date"))
        assertEquals("วันที่สิ้นสุด", thai.t("To date"))
        assertEquals("แสดงรายงาน", thai.t("Show report"))
        assertEquals("เดือนก่อนหน้า", thai.t("Previous month"))
        assertEquals("เดือนถัดไป", thai.t("Next month"))
        assertEquals("ปีก่อนหน้า", thai.t("Previous year"))
        assertEquals("ปีถัดไป", thai.t("Next year"))
        assertEquals("ลิงก์สั่งซื้อด้วยตนเอง", thai.t("Self-order URL"))
        assertEquals("เปิดใช้การสั่งซื้อด้วยตนเอง", thai.t("Enable self order"))
        assertEquals(
            "แสดง QR สั่งซื้อด้วยตนเองบนบิลก่อนชำระและปกโบรชัวร์ ค่าเริ่มต้นคือปิด ต้องมีลิงก์สั่งซื้อด้วยตนเองที่ถูกต้อง",
            thai.t("Show the self-order QR on the pre-sale bill and brochure cover. Default is off. A valid Self-order URL is required."),
        )
        assertEquals("บิลก่อนชำระ", thai.t("Pre-sale bill"))
        assertEquals(
            "สำเนาสำหรับลูกค้า · ไม่ใช่ใบเสร็จ",
            thai.t("Customer copy · not a receipt"),
        )
        assertEquals(
            "ลูกค้าสามารถสแกน QR บนบิลก่อนชำระหรือปกโบรชัวร์เพื่อเปิดลิงก์นี้ได้เมื่อเปิดใช้การสั่งซื้อด้วยตนเอง วางลิงก์สั่งซื้อของลูกค้าจาก PowerPOS-online เช่น https://your-domain/PowerPOS/self-order.php?t=...",
            thai.t("Customers can scan the QR on the pre-sale bill or brochure cover to open this link when self order is enabled. Paste the customer self-order link from PowerPOS-online, for example https://your-domain/PowerPOS/self-order.php?t=..."),
        )
        assertEquals(
            "กรุณากรอกลิงก์สั่งซื้อด้วยตนเองก่อนเปิดใช้การสั่งซื้อด้วยตนเอง",
            thai.t("Enter the self-order URL before enabling self order."),
        )
        assertEquals(
            "ไม่สามารถพิมพ์บิลก่อนชำระได้",
            thai.t("The pre-sale bill could not be printed."),
        )
        assertEquals(
            "ไม่สามารถโหลดบิลก่อนชำระได้",
            thai.t("The pre-sale bill could not be loaded."),
        )
        assertEquals(
            "กรุณากรอกลิงก์สั่งซื้อด้วยตนเองแบบเต็มที่ขึ้นต้นด้วย http:// หรือ https://",
            thai.t("Enter a full http:// or https:// self-order link."),
        )
        assertEquals(
            "กรุณาใช้ที่อยู่ LAN หรือที่อยู่สาธารณะ ลิงก์ localhost ใช้งานได้เฉพาะบนอุปกรณ์นี้",
            thai.t("Use a LAN or public address; localhost links only work on this device."),
        )
        assertEquals(
            "ยอดขาย หมวดหมู่ยอดนิยม และสินค้าขายดีในช่วงวันที่ที่เลือก",
            thai.t("Sales, favorite categories and top items for the selected dates."),
        )
        assertEquals(
            "วันที่เริ่มต้นต้องไม่เกินวันที่สิ้นสุด",
            thai.t("From date must be on or before To date."),
        )
        assertEquals("กำลังบันทึก…", thai.t("Saving…"))
        assertEquals("โลโก้ร้าน", thai.t("Shop logo"))
        assertEquals("อัปโหลดโลโก้", thai.t("Upload logo"))
        assertEquals("เปลี่ยนโลโก้", thai.t("Change logo"))
        assertEquals("สแกนบาร์โค้ดหรือ QR", thai.t("Scan barcode or QR"))
        assertEquals("กรอกโค้ดเอง", thai.t("Enter code manually"))
        assertEquals("อนุญาตให้ใช้กล้อง", thai.t("Allow camera"))
        assertEquals("กำลังเปิดกล้อง…", thai.t("Starting camera…"))
        assertEquals("ค้นหา พิมพ์ หรือสแกนบาร์โค้ด", thai.t("Search, type or scan a barcode"))
        assertEquals(
            "แท็บด้านบนของหน้าขาย การลบหมวดหมู่จะลบสินค้าและรูปภาพที่จัดเก็บไว้ด้วย",
            thai.t("Tabs at the top of the register. Deleting a category also deletes its products and stored photos."),
        )
    }

    @Test
    fun thaiTranslatesDynamicMessagesAndKeepsTheirValues() {
        assertEquals("27 สินค้า · 16 ส่วนเสริมที่เปิดใช้", thai.t("27 products · 16 active add-ons"))
        assertEquals("3 บิลวันนี้", thai.t("3 bills today"))
        assertEquals("1 สินค้า", thai.t("1 product"))
        assertEquals("ลบ \"Drinks\"?", thai.t("Delete \"Drinks\"?"))
        assertEquals("ชำระ ฿148.73", thai.t("Charge ฿148.73"))
        assertEquals("ชำระเสร็จสิ้น · ฿148.73", thai.t("Complete sale · ฿148.73"))
        assertEquals("การขาย POWERPOS-270101-0001 เสร็จสิ้น", thai.t("Sale POWERPOS-270101-0001 completed."))
        assertEquals("คุณใช้เวอร์ชันล่าสุดแล้ว (2.3.0)", thai.t("You're on the latest version (2.3.0)."))
        assertEquals("เลือกแล้ว 2 จาก 2", thai.t("2 of 2 selected"))
        assertEquals("นำเข้า 2 โฟลเดอร์", thai.t("Import 2 folders"))
        assertEquals("หมวดหมู่: Import Test Drinks", thai.t("Category: Import Test Drinks"))
        assertEquals("3 สร้าง · 0 อัปเดต · 1 ปัญหา", thai.t("3 products created · 0 products updated · 1 issue"))
        assertEquals("2 โฟลเดอร์หมวดหมู่ · 4 JPG · พร้อม 3", thai.t("2 category folders · 4 JPGs · 3 ready"))
        assertEquals("หมวดหมู่ใหม่ 2 · บาร์โค้ดอัตโนมัติ 1", thai.t("2 new categories · 1 auto barcode"))
        assertEquals("เหลือ 12", thai.t("12 left"))
        assertEquals("ทั้งหมด · 27", thai.t("All · 27"))
        assertEquals("ราคา ฿89.00 ฐาน + ฿10.00 ส่วนเสริม", thai.t("Price ฿89.00 base + ฿10.00 add-ons"))
        assertEquals("1 ส่วนเสริมที่เลือก", thai.t("1 add-on selected"))
        assertEquals("Dish · ไม่มีบาร์โค้ด", thai.t("Dish · No barcode"))
        assertEquals("ไม่จัดหมวดหมู่ · 0029", thai.t("Uncategorised · 0029"))
        assertEquals(
            "การลบหมวดหมู่นี้จะลบ 2 สินค้าและรูปภาพที่จัดเก็บไว้อย่างถาวร ประวัติการขายยังคงอยู่ และไม่สามารถย้อนกลับได้",
            thai.t("Deleting this category will permanently delete 2 products and any stored photos. Sales history is kept. This cannot be undone."),
        )
        assertEquals("ลบหมวดหมู่แล้ว · ลบ 2 สินค้าและ 3 รูปภาพ", thai.t("Category deleted · 2 products and 3 photos deleted."))
        assertEquals("ลบหมวดหมู่แล้ว · ลบ 1 สินค้า", thai.t("Category deleted · 1 product deleted."))
        assertEquals(
            "หมวดหมู่ว่างนี้จะถูกลบอย่างถาวร ประวัติการขายยังคงอยู่",
            thai.t("This empty category will be permanently deleted. Sales history is kept."),
        )
    }

    @Test
    fun thaiDoesNotTranslateUserEnteredData() {
        assertEquals("Pad Thai", thai.t("Pad Thai"))
        assertEquals("PowerPOS Demo Shop", thai.t("PowerPOS Demo Shop"))
        assertEquals("Import Test Drinks", thai.t("Import Test Drinks"))
        assertEquals("CNN-AUTO-720c8f344e", thai.t("CNN-AUTO-720c8f344e"))
        assertEquals("฿148.73", thai.t("฿148.73"))
        assertEquals("English", thai.t("English"))
        assertEquals("ไทย", thai.t("ไทย"))
    }

    @Test
    fun thaiTranslatesPriceTierLabelsAndMessages() {
        assertEquals("Walk-in", thai.t("Walk-in"))
        assertEquals("สมาชิก", thai.t("Member"))
        assertEquals("VIP", thai.t("VIP"))
        assertEquals(
            "สมาชิกและ VIP จะใช้ราคา Walk-in แทนเมื่อตั้งเป็น 0",
            thai.t("Member and VIP fall back to Walk-in when set to 0."),
        )
        assertEquals("ผู้ดูแลระบบ · สมาชิก", thai.t("Administrator · Member"))
        assertEquals("แคชเชียร์ · Walk-in", thai.t("Cashier · Walk-in"))
        assertEquals(
            "Walk-in ฿35.00 · สมาชิก ฿30.00 · VIP ฿25.00",
            thai.t("Walk-in ฿35.00 · Member ฿30.00 · VIP ฿25.00"),
        )
        assertEquals(
            "เลือกได้ตามต้องการ ราคาส่วนเสริมจะถูกรวมกับราคาสมาชิก",
            thai.t("Tick as many as you need. Add-on prices are added together and to the Member price."),
        )
        assertEquals(
            "ผู้ดูแลระบบ · admin · ราคาเริ่มต้น VIP",
            thai.t("Administrator · admin · default VIP"),
        )
        assertEquals("ราคา ฿89.00 ฐาน", thai.t("Price ฿89.00 base"))
    }

    @Test
    fun thaiTranslatesKitchenPrinterLabelsAndMessages() {
        assertEquals("เครื่องพิมพ์ครัว", thai.t("KITCHEN PRINTER"))
        assertEquals("เปิดใช้การพิมพ์ครัว", thai.t("Enable kitchen printing"))
        assertEquals("ส่งไปครัว", thai.t("Send to kitchen"))
        assertEquals("ทดสอบพิมพ์", thai.t("Test print"))
        assertEquals("พอร์ต", thai.t("Port"))
        assertEquals("ป้ายชื่อเครื่องพิมพ์", thai.t("Printer label"))
        assertEquals("กำลังส่ง…", thai.t("Sending…"))
        assertEquals(
            "กรอกที่อยู่ IP หรือชื่อโฮสต์ของเครื่องพิมพ์ครัวอย่างน้อยหนึ่งรายการ",
            thai.t("Enter at least one kitchen printer IP address or hostname."),
        )
        assertEquals(
            "พอร์ตเครื่องพิมพ์ครัวต้องเป็นจำนวนเต็มระหว่าง 1 ถึง 65535",
            thai.t("Kitchen printer port must be a whole number between 1 and 65535."),
        )
        assertEquals("ไม่มีรายการที่จะส่งไปครัว", thai.t("There are no items to send to the kitchen."))
        assertEquals("ไม่สามารถสร้างตั๋วครัวได้", thai.t("The kitchen ticket could not be built."))
        assertEquals("ส่งตั๋วครัวแล้ว · 2 เครื่องพิมพ์", thai.t("Kitchen ticket sent · 2 printers."))
        assertEquals("ส่งตั๋วครัวแล้ว · 1 เครื่องพิมพ์", thai.t("Kitchen ticket sent · 1 printer."))
        assertEquals(
            "ส่งตั๋วครัวแล้ว 1 จาก 2 เครื่องพิมพ์ ติดต่อ 192.168.1.23 ไม่ได้",
            thai.t("Kitchen ticket sent to 1 of 2 printers. Could not reach 192.168.1.23."),
        )
        assertEquals(
            "พิมพ์ครัวไม่สำเร็จ ติดต่อ 192.168.1.23 ไม่ได้",
            thai.t("Kitchen print failed. Could not reach 192.168.1.23."),
        )
        assertEquals("พิมพ์ครัวไม่สำเร็จ", thai.t("Kitchen print failed."))
    }

    @Test
    fun thaiTranslatesImageBackupLabelsAndMessages() {
        assertEquals("สำรองรูปภาพ", thai.t("IMAGE BACKUP"))
        assertEquals("สำรองรูปภาพตอนนี้", thai.t("Back up images now"))
        assertEquals("กำลังสำรองรูปภาพ…", thai.t("Backing up…"))
        assertEquals(
            "โลโก้ร้าน (shoplogo.png) และการตั้งค่าร้าน (shopsetting.json) จะอยู่ที่ระดับบนสุด รูปสินค้าแต่ละรูปจะถูกบันทึกไว้ในโฟลเดอร์ของหมวดหมู่โดยใช้ชื่อแบบนำเข้า barcode_description_qty_unit_price1_price2_price3.jpg จากข้อมูลสินค้าปัจจุบัน รูปภาพที่ใช้งานยังคงอยู่ในพื้นที่ส่วนตัว",
            thai.t("The shop logo (shoplogo.png) and shop settings (shopsetting.json) stay at the top level; each product photo is saved in its category folder using the import name barcode_description_qty_unit_price1_price2_price3.jpg from current product data. Working images stay private."),
        )
        assertEquals(
            "อนุญาตให้เข้าถึงพื้นที่จัดเก็บเพื่อบันทึกรูปภาพใน Download/PowerPOS",
            thai.t("Allow storage access to save images in Download/PowerPOS."),
        )
        assertEquals(
            "มีรูปภาพทั้งหมดใน Download/PowerPOS แล้ว",
            thai.t("All images are already in Download/PowerPOS."),
        )
        assertEquals("ไม่สามารถสำรองรูปภาพได้", thai.t("The images could not be backed up."))
        assertEquals(
            "สำรองรูปภาพไปยัง Download/PowerPOS แล้ว · ไฟล์ใหม่ 3",
            thai.t("Images backed up to Download/PowerPOS · 3 new files."),
        )
        assertEquals(
            "สำรองรูปภาพไปยัง Download/PowerPOS แล้ว · ไฟล์ใหม่ 1",
            thai.t("Images backed up to Download/PowerPOS · 1 new file."),
        )
    }

    @Test
    fun thaiTranslatesZipBackupLabelsAndMessages() {
        assertEquals("สำรองข้อมูล ZIP", thai.t("ZIP BACKUP"))
        assertEquals("สำรองข้อมูลเป็น ZIP", thai.t("Back up to ZIP"))
        assertEquals("กำลังสร้าง ZIP…", thai.t("Creating ZIP…"))
        assertEquals(
            "สร้างไฟล์ ZIP หนึ่งไฟล์ใน Download/PowerPOS ประกอบด้วยฐานข้อมูล (การขาย สินค้า สต็อก บิลที่พักไว้ ผู้ใช้ และการตั้งค่า) รูปสินค้าทั้งหมด โลโก้ร้าน และ shopsetting.json โปรดเก็บเป็นความลับ ไฟล์ไม่ได้เข้ารหัส",
            thai.t("Creates one ZIP file in Download/PowerPOS with the database (sales, products, stock, held bills, users and settings), every product photo, the shop logo and shopsetting.json. Keep it private; the file is not encrypted."),
        )
        assertEquals("แชร์ ZIP", thai.t("Share ZIP"))
        assertEquals("ไม่สามารถสร้างไฟล์สำรอง ZIP ได้", thai.t("The backup ZIP could not be created."))
        assertEquals("ไม่มีแอปสำหรับแชร์ไฟล์สำรอง", thai.t("No app is available to share the backup."))
        assertEquals(
            "สร้างไฟล์สำรอง ZIP แล้ว แต่ Download/PowerPOS ไม่พร้อมใช้งานบนอุปกรณ์นี้",
            thai.t("Backup ZIP created, but Download/PowerPOS is unavailable on this device."),
        )
        assertEquals(
            "สำรองข้อมูล ZIP ไปยัง Download/PowerPOS แล้ว · 24.1 MB",
            thai.t("Backup ZIP saved to Download/PowerPOS · 24.1 MB."),
        )
        assertEquals("24.1 MB · 503 รูปภาพ", thai.t("24.1 MB · 503 photos"))
        assertEquals("24.1 MB · 1 รูปภาพ", thai.t("24.1 MB · 1 photo"))
    }

    @Test
    fun thaiTranslatesEmailReceiptLabelsAndMessages() {
        assertEquals("อีเมล PDF", thai.t("Email PDF"))
        assertEquals("กำลังเตรียม…", thai.t("Preparing…"))
        assertEquals("ส่งใบเสร็จทางอีเมล", thai.t("Email receipt"))
        assertEquals(
            "แนบ PDF · เปิดแอปอีเมล · คั่นอีเมลหลายรายการด้วย ; หรือ ,",
            thai.t("PDF attached · opens your email app · separate emails with ; or ,"),
        )
        assertEquals("ถึง", thai.t("To"))
        assertEquals("สร้าง PDF", thai.t("Create PDF"))
        assertEquals(
            "กรุณากรอกอีเมลอย่างน้อยหนึ่งรายการ",
            thai.t("Enter at least one email address."),
        )
        assertEquals(
            "กรุณากรอกอีเมลให้ถูกต้อง: not-an-email",
            thai.t("Enter a valid email address: not-an-email"),
        )
        assertEquals(
            "ไม่มีแอปอีเมลสำหรับส่งใบเสร็จ",
            thai.t("No email app is available to send the receipt."),
        )
        assertEquals(
            "ไม่สามารถสร้าง PDF ของใบเสร็จได้",
            thai.t("The receipt PDF could not be created."),
        )
        assertEquals("ไฟล์ PDF ของใบเสร็จว่างเปล่า", thai.t("The receipt PDF is empty."))
        assertEquals(
            "ไม่สามารถสร้างใบเสร็จ HTML ได้",
            thai.t("The HTML receipt could not be created."),
        )
        assertEquals(
            "ไม่สามารถคัดลอกใบเสร็จได้",
            thai.t("The receipt could not be copied."),
        )
    }

    @Test
    fun surroundingWhitespaceIsPreserved() {
        assertEquals("  ยกเลิก  ", thai.t("  Cancel  "))
        assertEquals("\nปิด\n", thai.t("\nClose\n"))
    }

    @Test
    fun languageKeysRoundTripAndUnknownFallsBackToEnglish() {
        assertEquals(AppLanguage.EN, AppLanguage.fromKey("en"))
        assertEquals(AppLanguage.TH, AppLanguage.fromKey("th"))
        assertEquals(AppLanguage.EN, AppLanguage.fromKey("thai"))
        assertEquals(AppLanguage.EN, AppLanguage.fromKey(null))
        assertEquals("en", AppLanguage.EN.key)
        assertEquals("th", AppLanguage.TH.key)
    }
}
