package com.powerpos.mobile.ui.i18n

/**
 * Thai interface dictionary. Static labels are translated by exact match;
 * dynamic messages with counts, names or amounts are handled by the ordered
 * rules below so user-entered product and shop data stays unchanged.
 */
internal object ThaiTranslations {
    private val exact: Map<String, String> = mapOf(
        // Common controls
        "Cancel" to "ยกเลิก",
        "Close" to "ปิด",
        "Done" to "เสร็จสิ้น",
        "Save changes" to "บันทึกการเปลี่ยนแปลง",
        "Delete" to "ลบ",
        "Edit" to "แก้ไข",
        "Remove" to "นำออก",
        "Share" to "แชร์",
        "Copy" to "คัดลอก",
        "Dismiss" to "ปิด",
        "Later" to "ภายหลัง",
        "Not now" to "ไม่ใช่ตอนนี้",
        "Change" to "เปลี่ยน",
        "Select all" to "เลือกทั้งหมด",
        "Clear" to "ล้าง",
        "Retry download" to "ลองดาวน์โหลดอีกครั้ง",
        "Checking…" to "กำลังตรวจสอบ…",
        "Preparing…" to "กำลังเตรียม…",
        "Loading" to "กำลังโหลด",
        "Unknown error" to "ข้อผิดพลาดที่ไม่รู้จัก",

        // Login
        "Sign in" to "เข้าสู่ระบบ",
        "Sign out" to "ออกจากระบบ",
        "Welcome back" to "ยินดีต้อนรับกลับ",
        "Sign in to open the register on this device." to "เข้าสู่ระบบเพื่อเปิดหน้าขายบนอุปกรณ์นี้",
        "Username" to "ชื่อผู้ใช้",
        "Password" to "รหัสผ่าน",
        "DEMO ACCOUNTS" to "บัญชีสาธิต",
        "Admin" to "ผู้ดูแลระบบ",
        "Manager" to "ผู้จัดการ",
        "Cashier" to "แคชเชียร์",
        "Point of sale that keeps working when the internet doesn't." to "ระบบขายหน้าร้านที่ทำงานต่อได้แม้อินเทอร์เน็ตขาดหาย",
        "SQLite · offline · no account needed on this device" to "SQLite · ออฟไลน์ · ไม่ต้องใช้บัญชีบนอุปกรณ์นี้",
        "New installs include the demo shop and accounts. Change the default passwords before real use." to "การติดตั้งใหม่มีร้านและบัญชีสาธิต กรุณาเปลี่ยนรหัสผ่านเริ่มต้นก่อนใช้งานจริง",
        "Switch to dark theme" to "เปลี่ยนเป็นธีมมืด",
        "Switch to light theme" to "เปลี่ยนเป็นธีมสว่าง",
        "Switch language" to "เปลี่ยนภาษา",
        "Preparing your offline shop…" to "กำลังเตรียมร้านออฟไลน์ของคุณ…",

        // Navigation and drawer
        "Point of Sale" to "หน้าขาย",
        "Pending bills" to "บิลที่พักไว้",
        "Products & add-ons" to "สินค้าและส่วนเสริม",
        "Sales" to "การขาย",
        "Reports" to "รายงาน",
        "Shop settings" to "ตั้งค่าร้าน",
        "Offline point of sale" to "ระบบขายหน้าร้านออฟไลน์",
        "Add-ons, cart, bills and sale history are stored locally in SQLite." to "ส่วนเสริม ตะกร้า บิล และประวัติการขายจัดเก็บไว้ใน SQLite บนอุปกรณ์",
        "PowerPOS could not start" to "PowerPOS ไม่สามารถเริ่มต้นได้",
        "PowerPOS closed unexpectedly" to "PowerPOS ปิดตัวลงโดยไม่คาดคิด",
        "Share crash report" to "แชร์รายงานข้อผิดพลาด",
        "Crash report copied." to "คัดลอกรายงานข้อผิดพลาดแล้ว",

        // Products and categories
        "Product catalogue" to "แคตตาล็อกสินค้า",
        "Import folder" to "นำเข้าโฟลเดอร์",
        "Categories" to "หมวดหมู่",
        "Export brochure" to "ส่งออกโบรชัวร์",
        "New product" to "เพิ่มสินค้า",
        "Add at least one product before exporting a brochure." to "เพิ่มสินค้าอย่างน้อยหนึ่งรายการก่อนส่งออกโบรชัวร์",
        "The brochure could not be created." to "ไม่สามารถสร้างโบรชัวร์ได้",
        "No app is available to share the brochure." to "ไม่มีแอปสำหรับแชร์โบรชัวร์",
        "View only. An Administrator or Manager can edit products, add-ons and categories." to "ดูได้อย่างเดียว ผู้ดูแลระบบหรือผู้จัดการจึงจะแก้ไขสินค้า ส่วนเสริม และหมวดหมู่ได้",
        "Search name, barcode or category" to "ค้นหาชื่อ บาร์โค้ด หรือหมวดหมู่",
        "Build your catalogue" to "สร้างแคตตาล็อกของคุณ",
        "Add a product with its price and stock, then give it add-ons customers can choose at the register." to "เพิ่มสินค้าพร้อมราคาและสต็อก จากนั้นเพิ่มส่วนเสริมที่ลูกค้าเลือกได้ที่หน้าขาย",
        "No matching products" to "ไม่พบสินค้าที่ตรงกัน",
        "Try another search, or add a new product." to "ลองค้นหาอื่น หรือเพิ่มสินค้าใหม่",
        "Uncategorised" to "ไม่จัดหมวดหมู่",
        "No barcode" to "ไม่มีบาร์โค้ด",
        "Out of stock" to "สินค้าหมด",
        "No add-ons" to "ไม่มีส่วนเสริม",
        "Clear product search" to "ล้างการค้นหาสินค้า",
        "Tabs at the top of the register. Deleting a category also deletes its products and stored photos." to "แท็บด้านบนของหน้าขาย การลบหมวดหมู่จะลบสินค้าและรูปภาพที่จัดเก็บไว้ด้วย",
        "No categories yet. Add one to group products on the register." to "ยังไม่มีหมวดหมู่ เพิ่มหมวดหมู่เพื่อจัดกลุ่มสินค้าบนหน้าขาย",
        "Add category" to "เพิ่มหมวดหมู่",
        "Edit category" to "แก้ไขหมวดหมู่",
        "Delete category" to "ลบหมวดหมู่",
        "Category name" to "ชื่อหมวดหมู่",
        "Tab colour" to "สีของแท็บ",
        "New category" to "หมวดหมู่ใหม่",
        "Category added." to "เพิ่มหมวดหมู่แล้ว",
        "Category updated." to "อัปเดตหมวดหมู่แล้ว",
        "Category deleted." to "ลบหมวดหมู่แล้ว",
        "The category could not be saved." to "ไม่สามารถบันทึกหมวดหมู่ได้",
        "The category could not be deleted." to "ไม่สามารถลบหมวดหมู่ได้",
        "Selected colour" to "สีที่เลือก",
        "Category name is required." to "ต้องระบุชื่อหมวดหมู่",
        "Category names must be 60 characters or fewer." to "ชื่อหมวดหมู่ต้องไม่เกิน 60 ตัวอักษร",
        "Another category already uses this name." to "มีหมวดหมู่อื่นใช้ชื่อนี้อยู่แล้ว",
        "Category not found." to "ไม่พบหมวดหมู่",
        "Category not found in this shop." to "ไม่พบหมวดหมู่ในร้านนี้",
        "The category folder name is empty." to "ชื่อโฟลเดอร์หมวดหมู่ว่างเปล่า",
        "Only an Administrator or Manager can manage categories." to "เฉพาะผู้ดูแลระบบหรือผู้จัดการเท่านั้นที่จัดการหมวดหมู่ได้",

        // Product editor and add-ons
        "Add product" to "เพิ่มสินค้า",
        "Edit product" to "แก้ไขสินค้า",
        "Create an item and the add-ons customers can choose." to "สร้างสินค้าและส่วนเสริมที่ลูกค้าเลือกได้",
        "Update prices, stock, photo and add-on choices." to "อัปเดตราคา สต็อก รูปภาพ และตัวเลือกส่วนเสริม",
        "BASICS" to "ข้อมูลพื้นฐาน",
        "Description" to "รายละเอียด",
        "Barcode" to "บาร์โค้ด",
        "Unit" to "หน่วย",
        "PRICING & STOCK" to "ราคาและสต็อก",
        "Stock qty" to "จำนวนสต็อก",
        "Stock quantity" to "จำนวนสต็อก",
        "Low-stock level" to "ระดับสต็อกต่ำ",
        "Walk-in" to "Walk-in",
        "Member" to "สมาชิก",
        "VIP" to "VIP",
        "Cost" to "ต้นทุน",
        "Member and VIP fall back to Walk-in when set to 0." to "สมาชิกและ VIP จะใช้ราคา Walk-in แทนเมื่อตั้งเป็น 0",
        "PHOTO" to "รูปภาพ",
        "No product photo" to "ไม่มีรูปสินค้า",
        "Choose photo" to "เลือกรูปภาพ",
        "Change photo" to "เปลี่ยนรูปภาพ",
        "New photo" to "รูปภาพใหม่",
        "Saved photo" to "รูปภาพที่บันทึกแล้ว",
        "Will be removed" to "จะถูกลบ",
        "ADD-ON OPTIONS" to "ตัวเลือกส่วนเสริม",
        "Customers can tick any number of these when they add the item. Prices are added together and to the selected tier price." to "ลูกค้าเลือกส่วนเสริมเหล่านี้ได้หลายรายการเมื่อเพิ่มสินค้า ราคาจะบวกเพิ่มจากราคาตามระดับที่เลือก",
        "Add add-on" to "เพิ่มส่วนเสริม",
        "Add-on name" to "ชื่อส่วนเสริม",
        "Extra" to "เพิ่ม",
        "No add-on options yet. Add choices such as \"Extra shot\" or \"No sugar\" with an extra price." to "ยังไม่มีตัวเลือกส่วนเสริม เพิ่มตัวเลือก เช่น \"เพิ่มช็อต\" หรือ \"ไม่ใส่น้ำตาล\" พร้อมราคาเพิ่ม",
        "Removing an add-on stops offering it at the register. Existing receipts keep its name and price, and held bills using it will ask to be rebuilt." to "การนำส่วนเสริมออกจะหยุดเสนอที่หน้าขาย ใบเสร็จเดิมยังเก็บชื่อและราคาไว้ และบิลที่พักไว้ที่ใช้ส่วนเสริมนี้จะต้องสร้างใหม่",
        "Delete product" to "ลบสินค้า",
        "Check the product details." to "ตรวจสอบรายละเอียดสินค้า",
        "Product added." to "เพิ่มสินค้าแล้ว",
        "Product updated." to "อัปเดตสินค้าแล้ว",
        "Product deleted." to "ลบสินค้าแล้ว",
        "Set quantity" to "ตั้งค่าจำนวน",
        "Quantity" to "จำนวน",
        "Decrease quantity" to "ลดจำนวน",
        "Increase quantity" to "เพิ่มจำนวน",
        "Choose add-ons" to "เลือกส่วนเสริม",
        "Choose add-ons for this item" to "เลือกส่วนเสริมสำหรับรายการนี้",
        "Price with selected add-ons" to "ราคารวมส่วนเสริมที่เลือก",
        "Free" to "ฟรี",
        "No add-ons selected" to "ไม่ได้เลือกส่วนเสริม",
        "Add-ons" to "ส่วนเสริม",
        "Product description is required." to "ต้องระบุรายละเอียดสินค้า",
        "Product descriptions must be 190 characters or fewer." to "รายละเอียดสินค้าต้องไม่เกิน 190 ตัวอักษร",
        "Barcode must be 1-64 characters using letters, numbers, dots or dashes." to "บาร์โค้ดต้องมี 1-64 ตัวอักษร ใช้ได้ทั้งตัวอักษร ตัวเลข จุด หรือขีด",
        "Prices and cost cannot be negative." to "ราคาและต้นทุนต้องไม่ติดลบ",
        "Low-stock level cannot be negative." to "ระดับสต็อกต่ำต้องไม่ติดลบ",
        "Stock cannot be negative for this shop." to "สต็อกติดลบไม่ได้สำหรับร้านนี้",
        "Another product already uses this barcode." to "มีสินค้าอื่นใช้บาร์โค้ดนี้อยู่แล้ว",
        "Product not found." to "ไม่พบสินค้า",
        "The product could not be saved." to "ไม่สามารถบันทึกสินค้าได้",
        "The product could not be deleted." to "ไม่สามารถลบสินค้าได้",
        "Only an Administrator or Manager can manage products and add-ons." to "เฉพาะผู้ดูแลระบบหรือผู้จัดการเท่านั้นที่จัดการสินค้าและส่วนเสริมได้",
        "Select at least one product." to "เลือกสินค้าอย่างน้อยหนึ่งรายการ",
        "No matching products were found." to "ไม่พบสินค้าที่ตรงกัน",
        "The selected image is empty." to "รูปภาพที่เลือกไม่มีข้อมูล",
        "The product image folder could not be created." to "ไม่สามารถสร้างโฟลเดอร์รูปสินค้าได้",
        "That file is not an image PowerPOS can display." to "ไฟล์นั้นไม่ใช่รูปภาพที่ PowerPOS แสดงได้",
        "Choose an image smaller than 12 MB." to "เลือกรูปภาพที่มีขนาดไม่เกิน 12 MB",
        "The selected image could not be read." to "ไม่สามารถอ่านรูปภาพที่เลือกได้",
        "A product can have at most 20 add-ons." to "สินค้าหนึ่งรายการมีส่วนเสริมได้ไม่เกิน 20 รายการ",

        // Cart and checkout
        "Current order" to "รายการปัจจุบัน",
        "Clear order" to "ล้างรายการ",
        "Start the order" to "เริ่มรายการ",
        "Tap a product to add it. Each add-on combination becomes its own line." to "แตะสินค้าเพื่อเพิ่ม การรวมส่วนเสริมแต่ละแบบจะแยกเป็นคนละบรรทัด",
        "ORDER SUMMARY" to "สรุปรายการ",
        "Subtotal" to "ยอดรวมย่อย",
        "Discount" to "ส่วนลด",
        "Add discount" to "เพิ่มส่วนลด",
        "Service charge" to "ค่าบริการ",
        "Total" to "ยอดรวม",
        "Hold" to "พักบิล",
        "Hold bill" to "พักบิล",
        "Hold this bill" to "พักบิลนี้",
        "Bill note (optional)" to "หมายเหตุบิล (ไม่บังคับ)",
        "Add a short note so the bill is easy to find in Pending bills. Add-ons stay with their lines." to "เพิ่มหมายเหตุสั้น ๆ เพื่อให้หาบิลได้ง่ายในบิลที่พักไว้ ส่วนเสริมจะยังอยู่กับรายการ",
        "Clear this order?" to "ล้างรายการนี้?",
        "Every line, including its add-ons, will be removed. Held bills are not affected." to "ทุกรายการรวมถึงส่วนเสริมจะถูกลบ บิลที่พักไว้ไม่ได้รับผลกระทบ",
        "Bill discount" to "ส่วนลดบิล",
        "Discount amount" to "จำนวนส่วนลด",
        "Apply discount" to "ใช้ส่วนลด",
        "Clear search" to "ล้างการค้นหา",
        "Take payment" to "รับชำระเงิน",
        "Amount received" to "จำนวนเงินที่รับ",
        "Exact amount" to "พอดี",
        "PAYMENT METHOD" to "วิธีชำระเงิน",
        "Cash" to "เงินสด",
        "Card" to "บัตร",
        "Bank transfer" to "โอนผ่านธนาคาร",
        "Other" to "อื่น ๆ",
        "Cash received" to "เงินสดที่รับ",
        "Scan to pay" to "สแกนเพื่อชำระ",
        "QR is generated on this device and works offline." to "QR ถูกสร้างบนอุปกรณ์นี้และใช้ได้แบบออฟไลน์",
        "QR unavailable" to "QR ไม่พร้อมใช้งาน",
        "Add a PromptPay ID in Shop settings to show a QR for this sale." to "เพิ่ม PromptPay ID ในการตั้งค่าร้านเพื่อแสดง QR สำหรับการขายนี้",
        "The amount received is less than the total due." to "จำนวนเงินที่รับน้อยกว่ายอดที่ต้องชำระ",
        "Enter the cash received." to "กรอกเงินสดที่รับ",
        "Enter a valid amount received." to "กรอกจำนวนเงินที่รับให้ถูกต้อง",
        "Enter a valid amount, for example 20 or 20.50." to "กรอกจำนวนเงินให้ถูกต้อง เช่น 20 หรือ 20.50",
        "The discount cannot be greater than the subtotal." to "ส่วนลดต้องไม่มากกว่ายอดรวมย่อย",
        "Enter a valid quantity." to "กรอกจำนวนให้ถูกต้อง",
        "Quantity must be greater than zero." to "จำนวนต้องมากกว่าศูนย์",
        "Quantity cannot exceed 100,000." to "จำนวนต้องไม่เกิน 100,000",
        "Only an Administrator or Manager can manage products and add-ons." to "เฉพาะผู้ดูแลระบบหรือผู้จัดการเท่านั้นที่จัดการสินค้าและส่วนเสริมได้",
        "Your account is not allowed to apply discounts." to "บัญชีของคุณไม่ได้รับอนุญาตให้ใช้ส่วนลด",
        "Add at least one product to the order." to "เพิ่มสินค้าอย่างน้อยหนึ่งรายการในรายการขาย",
        "The bill could not be held." to "ไม่สามารถพักบิลได้",
        "The sale could not be completed." to "ไม่สามารถชำระเงินได้",
        "The sale could not be opened." to "ไม่สามารถเปิดการขายได้",
        "That sale was not found." to "ไม่พบการขายนั้น",
        "The add-ons could not be changed." to "ไม่สามารถเปลี่ยนส่วนเสริมได้",
        "The item could not be added." to "ไม่สามารถเพิ่มสินค้าได้",
        "The item could not be added." to "ไม่สามารถเพิ่มสินค้าได้",
        "The shop data could not be refreshed." to "ไม่สามารถรีเฟรชข้อมูลร้านได้",
        "The report could not be loaded." to "ไม่สามารถโหลดรายงานได้",
        "The sales export could not be created." to "ไม่สามารถสร้างไฟล์ส่งออกการขายได้",
        "No app is available to receive the CSV." to "ไม่มีแอปสำหรับรับไฟล์ CSV",
        "The update could not be downloaded." to "ไม่สามารถดาวน์โหลดอัปเดตได้",
        "The downloaded update file is missing. Download it again." to "ไม่พบไฟล์อัปเดตที่ดาวน์โหลดไว้ กรุณาดาวน์โหลดอีกครั้ง",
        "Downloaded and verified. Android will ask you to confirm the update." to "ดาวน์โหลดและตรวจสอบแล้ว Android จะขอให้คุณยืนยันการอัปเดต",
        "Confirm the update in the Android installer." to "ยืนยันการอัปเดตในตัวติดตั้งของ Android",
        "Could not open the Android installer. Tap Install update to try again." to "ไม่สามารถเปิดตัวติดตั้ง Android ได้ แตะติดตั้งอัปเดตเพื่อลองอีกครั้ง",
        "Allow PowerPOS to install updates, then return here to finish." to "อนุญาตให้ PowerPOS ติดตั้งอัปเดต แล้วกลับมาที่นี่เพื่อเสร็จสิ้น",
        "Allow installs for PowerPOS in Android Settings, then tap Install update." to "อนุญาตการติดตั้งสำหรับ PowerPOS ในการตั้งค่า Android แล้วแตะติดตั้งอัปเดต",
        "Install unknown apps" to "ติดตั้งแอปที่ไม่รู้จัก",
        "View update" to "ดูอัปเดต",

        // Sales and reports
        "Recent receipts" to "ใบเสร็จล่าสุด",
        "Today's trading and every completed sale on this device." to "การขายวันนี้และทุกการขายที่เสร็จสิ้นบนอุปกรณ์นี้",
        "Today's revenue" to "รายได้วันนี้",
        "Based on today's sales" to "อิงจากการขายของวันนี้",
        "Average bill" to "บิลเฉลี่ย",
        "Held now" to "พักอยู่ตอนนี้",
        "Pending bills on this shop" to "บิลที่พักไว้ในร้านนี้",
        "Export sales CSV" to "ส่งออกการขายเป็น CSV",
        "No completed sales yet" to "ยังไม่มีการขายที่เสร็จสิ้น",
        "Charge an order from the register and its receipt, add-ons included, will appear here. You can reopen any receipt, print it or share it." to "ชำระรายการจากหน้าขาย ใบเสร็จซึ่งรวมส่วนเสริมจะแสดงที่นี่ คุณสามารถเปิดดู พิมพ์ หรือแชร์ใบเสร็จได้",
        "Shop performance" to "ผลประกอบการร้าน",
        "See how add-ons contribute alongside sales, payment mix and stock." to "ดูว่าส่วนเสริมช่วยเพิ่มยอดขายอย่างไร พร้อมสัดส่วนการชำระเงินและสต็อก",
        "Sales, favorite categories and top items for the selected dates." to "ยอดขาย หมวดหมู่ยอดนิยม และสินค้าขายดีในช่วงวันที่ที่เลือก",
        "From date" to "วันที่เริ่มต้น",
        "To date" to "วันที่สิ้นสุด",
        "Show report" to "แสดงรายงาน",
        "Previous month" to "เดือนก่อนหน้า",
        "Next month" to "เดือนถัดไป",
        "Previous year" to "ปีก่อนหน้า",
        "Next year" to "ปีถัดไป",
        "Enter the From date as YYYY-MM-DD." to "กรุณากรอกวันที่เริ่มต้นเป็น YYYY-MM-DD",
        "Enter the To date as YYYY-MM-DD." to "กรุณากรอกวันที่สิ้นสุดเป็น YYYY-MM-DD",
        "From date must be on or before To date." to "วันที่เริ่มต้นต้องไม่เกินวันที่สิ้นสุด",
        "Today" to "วันนี้",
        "Last 7 days" to "7 วันล่าสุด",
        "This month" to "เดือนนี้",
        "Calculating the report…" to "กำลังคำนวณรายงาน…",
        "Revenue" to "รายได้",
        "Completed bill totals in the selected range" to "ยอดรวมของบิลที่เสร็จสิ้นในช่วงที่เลือก",
        "Revenue ÷ completed bills" to "รายได้ ÷ บิลที่เสร็จสิ้น",
        "Items sold" to "จำนวนสินค้าที่ขาย",
        "Total quantity across all lines" to "จำนวนรวมทุกรายการ",
        "Add-on item revenue" to "รายได้จากรายการที่มีส่วนเสริม",
        "Items with add-ons" to "จำนวนรายการที่มีส่วนเสริม",
        "Quantity sold with at least one add-on" to "จำนวนที่ขายพร้อมส่วนเสริมอย่างน้อยหนึ่งรายการ",
        "Discounts" to "ส่วนลด",
        "Before service charge and VAT" to "ก่อนค่าบริการและ VAT",
        "Total collected" to "ยอดเก็บเงินรวม",
        "Takings breakdown" to "สรุปการรับเงิน",
        "Payment mix" to "สัดส่วนการชำระเงิน",
        "No payments recorded yet." to "ยังไม่มีการบันทึกการชำระเงิน",
        "How customers paid in this period" to "ลูกค้าชำระเงินอย่างไรในช่วงนี้",
        "Sales by day" to "ยอดขายรายวัน",
        "Top products" to "สินค้าขายดี",
        "Ranked by revenue; add-on badges show lines carrying a chosen option" to "เรียงตามรายได้ ป้ายส่วนเสริมแสดงรายการที่มีตัวเลือกที่ลูกค้าเลือก",
        "Low stock" to "สต็อกต่ำ",
        "Active products at or below their configured low-stock level" to "สินค้าที่ใช้งานอยู่ซึ่งมีสต็อกเท่ากับหรือต่ำกว่าระดับสต็อกต่ำที่กำหนด",
        "All active products are above their low-stock level." to "สินค้าที่ใช้งานอยู่ทั้งหมดมีสต็อกสูงกว่าระดับสต็อกต่ำ",
        "No product sales in this range yet." to "ยังไม่มียอดขายสินค้าในช่วงนี้",
        "No completed sales in this range yet." to "ยังไม่มีการขายที่เสร็จสิ้นในช่วงนี้",
        "With add-ons" to "มีส่วนเสริม",

        // Settings
        "These values drive the register, receipts and reports on this device." to "ค่าต่าง ๆ เหล่านี้ใช้กับหน้าขาย ใบเสร็จ และรายงานบนอุปกรณ์นี้",
        "Only an Administrator can change shop settings." to "เฉพาะผู้ดูแลระบบเท่านั้นที่เปลี่ยนการตั้งค่าร้านได้",
        "Only an Administrator can save shop settings. You can review them here and change the theme and language on this device." to "เฉพาะผู้ดูแลระบบเท่านั้นที่บันทึกการตั้งค่าร้านได้ คุณสามารถดูค่าที่นี่และเปลี่ยนธีมกับภาษาบนอุปกรณ์นี้ได้",
        "SHOP DETAILS" to "ข้อมูลร้าน",
        "Shop logo" to "โลโก้ร้าน",
        "Wide rectangle. PNG or JPG, up to 12 MB. Saved with Shop settings." to "สี่เหลี่ยมแนวนอน PNG หรือ JPG ไม่เกิน 12 MB บันทึกพร้อมการตั้งค่าร้าน",
        "No shop logo yet" to "ยังไม่มีโลโก้ร้าน",
        "Upload logo" to "อัปโหลดโลโก้",
        "Change logo" to "เปลี่ยนโลโก้",
        "New logo ready. Save settings to apply it." to "โลโก้ใหม่อยู่พร้อมแล้ว บันทึกการตั้งค่าเพื่อนำไปใช้",
        "Save settings to remove the logo." to "บันทึกการตั้งค่าเพื่อลบโลโก้",
        "The logo image is too detailed. Choose a simpler or smaller image." to "รูปโลโก้มีรายละเอียดมากเกินไป เลือกรูปที่เรียบง่ายหรือเล็กลง",
        "Shop name" to "ชื่อร้าน",
        "Address" to "ที่อยู่",
        "Phone" to "โทรศัพท์",
        "Receipt header" to "หัวใบเสร็จ",
        "Email" to "อีเมล",
        "Enable self order" to "เปิดใช้การสั่งซื้อด้วยตนเอง",
        "Show the self-order QR on the pre-sale bill and brochure cover. Default is off. A valid Self-order URL is required." to "แสดง QR สั่งซื้อด้วยตนเองบนบิลก่อนชำระและปกโบรชัวร์ ค่าเริ่มต้นคือปิด ต้องมีลิงก์สั่งซื้อด้วยตนเองที่ถูกต้อง",
        "Self-order URL" to "ลิงก์สั่งซื้อด้วยตนเอง",
        "Customers can scan the QR on the pre-sale bill or brochure cover to open this link when self order is enabled. Paste the customer self-order link from PowerPOS-online, for example https://your-domain/PowerPOS/self-order.php?t=..." to "ลูกค้าสามารถสแกน QR บนบิลก่อนชำระหรือปกโบรชัวร์เพื่อเปิดลิงก์นี้ได้เมื่อเปิดใช้การสั่งซื้อด้วยตนเอง วางลิงก์สั่งซื้อของลูกค้าจาก PowerPOS-online เช่น https://your-domain/PowerPOS/self-order.php?t=...",
        "Enter the self-order URL before enabling self order." to "กรุณากรอกลิงก์สั่งซื้อด้วยตนเองก่อนเปิดใช้การสั่งซื้อด้วยตนเอง",
        "The self-order URL must be 512 characters or fewer." to "ลิงก์สั่งซื้อด้วยตนเองต้องไม่เกิน 512 ตัวอักษร",
        "Enter a full http:// or https:// self-order link." to "กรุณากรอกลิงก์สั่งซื้อด้วยตนเองแบบเต็มที่ขึ้นต้นด้วย http:// หรือ https://",
        "Use a LAN or public address; localhost links only work on this device." to "กรุณาใช้ที่อยู่ LAN หรือที่อยู่สาธารณะ ลิงก์ localhost ใช้งานได้เฉพาะบนอุปกรณ์นี้",
        "Pre-sale bill" to "บิลก่อนชำระ",
        "Customer copy · not a receipt" to "สำเนาสำหรับลูกค้า · ไม่ใช่ใบเสร็จ",
        "The pre-sale bill could not be printed." to "ไม่สามารถพิมพ์บิลก่อนชำระได้",
        "The pre-sale bill could not be loaded." to "ไม่สามารถโหลดบิลก่อนชำระได้",
        "Receipt footer" to "ท้ายใบเสร็จ",
        "Currency symbol" to "สัญลักษณ์สกุลเงิน",
        "CHARGES, QUOTA & STOCK" to "ค่าบริการ โควตา และสต็อก",
        "Service charge %" to "ค่าบริการ %",
        "Daily bill quota" to "โควตาบิลต่อวัน",
        "Discount and service charge are calculated before VAT. Add-on prices are part of the item price before all three." to "ส่วนลดและค่าบริการถูกคำนวณก่อน VAT ราคาส่วนเสริมเป็นส่วนหนึ่งของราคาสินค้าก่อนทั้งสามอย่าง",
        "Allow negative stock" to "อนุญาตสต็อกติดลบ",
        "Let cashiers sell more than the recorded quantity on hand." to "ให้แคชเชียร์ขายได้มากกว่าจำนวนสต็อกที่มีอยู่",
        "PROMPTPAY" to "พร้อมเพย์",
        "PromptPay phone, national ID or e-wallet ID" to "เบอร์ PromptPay เลขบัตรประชาชน หรือ ID e-wallet",
        "Account name (shown beside QR)" to "ชื่อบัญชี (แสดงข้าง QR)",
        "Accepted examples: 0812345678, +66 81 234 5678, a 13-digit national ID or a 15-digit e-wallet ID. The QR is built and scanned offline." to "ตัวอย่างที่ใช้ได้: 0812345678, +66 81 234 5678 เลขบัตรประชาชน 13 หลัก หรือ ID e-wallet 15 หลัก QR ถูกสร้างและสแกนแบบออฟไลน์",
        "KITCHEN PRINTER" to "เครื่องพิมพ์ครัว",
        "Enable kitchen printing" to "เปิดใช้การพิมพ์ครัว",
        "Shows a Send to kitchen button in the open order. It prints the current items and leaves the sale and stock unchanged." to "แสดงปุ่มส่งไปครัวในรายการที่เปิดอยู่ ปุ่มนี้พิมพ์รายการปัจจุบันโดยไม่ปิดการขายและไม่เปลี่ยนสต็อก",
        "Printer IP address(es) or hostname(s)" to "ที่อยู่ IP หรือชื่อโฮสต์ของเครื่องพิมพ์",
        "Separate multiple printers with commas or semicolons. Repeated hosts print extra copies." to "คั่นเครื่องพิมพ์หลายเครื่องด้วยจุลภาคหรือเซมิโคลอน การใส่โฮสต์ซ้ำจะพิมพ์สำเนาเพิ่ม",
        "Port" to "พอร์ต",
        "Thai code page" to "รหัสหน้ารหัสอักขระไทย",
        "Printer label" to "ป้ายชื่อเครื่องพิมพ์",
        "Text-only ESC/POS over raw TCP. Page 20 is Thai character code 42 on most 80 mm printers; change it only if Thai text prints incorrectly. No logos or images are sent to the kitchen printer." to "ส่งข้อความ ESC/POS แบบข้อความล้วนผ่าน raw TCP หน้า 20 คือ Thai character code 42 บนเครื่องพิมพ์ 80 มม. ส่วนใหญ่ เปลี่ยนเฉพาะเมื่อข้อความไทยพิมพ์ผิดเท่านั้น ไม่มีการส่งโลโก้หรือรูปภาพไปยังเครื่องพิมพ์ครัว",
        "Test print" to "ทดสอบพิมพ์",
        "Send to kitchen" to "ส่งไปครัว",
        "Sending…" to "กำลังส่ง…",
        "There are no items to send to the kitchen." to "ไม่มีรายการที่จะส่งไปครัว",
        "Enable kitchen printing in Shop settings first." to "เปิดใช้การพิมพ์ครัวในการตั้งค่าร้านก่อน",
        "A kitchen ticket is already being sent." to "กำลังส่งตั๋วครัวอยู่แล้ว",
        "The kitchen ticket could not be built." to "ไม่สามารถสร้างตั๋วครัวได้",
        "Kitchen print failed." to "พิมพ์ครัวไม่สำเร็จ",
        "Enter at least one kitchen printer IP address or hostname." to "กรอกที่อยู่ IP หรือชื่อโฮสต์ของเครื่องพิมพ์ครัวอย่างน้อยหนึ่งรายการ",
        "Enter only printer IP addresses or hostnames, separated by commas or semicolons." to "กรอกเฉพาะที่อยู่ IP หรือชื่อโฮสต์ของเครื่องพิมพ์ คั่นด้วยจุลภาคหรือเซมิโคลอน",
        "Kitchen printer port must be a whole number between 1 and 65535." to "พอร์ตเครื่องพิมพ์ครัวต้องเป็นจำนวนเต็มระหว่าง 1 ถึง 65535",
        "Thai code page must be a whole number between 0 and 255." to "รหัสหน้ารหัสอักขระไทยต้องเป็นจำนวนเต็มระหว่าง 0 ถึง 255",
        "Printer label must be 32 characters or fewer." to "ป้ายชื่อเครื่องพิมพ์ต้องไม่เกิน 32 ตัวอักษร",
        "IMAGE BACKUP" to "สำรองรูปภาพ",
        "The shop logo (shoplogo.png) and shop settings (shopsetting.json) stay at the top level; each product photo is saved in its category folder using the import name barcode_description_qty_unit_price1_price2_price3.jpg from current product data. Working images stay private." to "โลโก้ร้าน (shoplogo.png) และการตั้งค่าร้าน (shopsetting.json) จะอยู่ที่ระดับบนสุด รูปสินค้าแต่ละรูปจะถูกบันทึกไว้ในโฟลเดอร์ของหมวดหมู่โดยใช้ชื่อแบบนำเข้า barcode_description_qty_unit_price1_price2_price3.jpg จากข้อมูลสินค้าปัจจุบัน รูปภาพที่ใช้งานยังคงอยู่ในพื้นที่ส่วนตัว",
        "Back up images now" to "สำรองรูปภาพตอนนี้",
        "Backing up…" to "กำลังสำรองรูปภาพ…",
        "Allow storage access to save images in Download/PowerPOS." to "อนุญาตให้เข้าถึงพื้นที่จัดเก็บเพื่อบันทึกรูปภาพใน Download/PowerPOS",
        "All images are already in Download/PowerPOS." to "มีรูปภาพทั้งหมดใน Download/PowerPOS แล้ว",
        "The images could not be backed up." to "ไม่สามารถสำรองรูปภาพได้",
        "ZIP BACKUP" to "สำรองข้อมูล ZIP",
        "Creates one ZIP file in Download/PowerPOS with the database (sales, products, stock, held bills, users and settings), every product photo, the shop logo and shopsetting.json. Keep it private; the file is not encrypted." to "สร้างไฟล์ ZIP หนึ่งไฟล์ใน Download/PowerPOS ประกอบด้วยฐานข้อมูล (การขาย สินค้า สต็อก บิลที่พักไว้ ผู้ใช้ และการตั้งค่า) รูปสินค้าทั้งหมด โลโก้ร้าน และ shopsetting.json โปรดเก็บเป็นความลับ ไฟล์ไม่ได้เข้ารหัส",
        "Back up to ZIP" to "สำรองข้อมูลเป็น ZIP",
        "Creating ZIP…" to "กำลังสร้าง ZIP…",
        "Share ZIP" to "แชร์ ZIP",
        "The backup ZIP could not be created." to "ไม่สามารถสร้างไฟล์สำรอง ZIP ได้",
        "No app is available to share the backup." to "ไม่มีแอปสำหรับแชร์ไฟล์สำรอง",
        "Backup ZIP created, but Download/PowerPOS is unavailable on this device." to "สร้างไฟล์สำรอง ZIP แล้ว แต่ Download/PowerPOS ไม่พร้อมใช้งานบนอุปกรณ์นี้",
        "UPDATES" to "อัปเดต",
        "Installed version" to "เวอร์ชันที่ติดตั้ง",
        "Check GitHub at launch" to "ตรวจสอบ GitHub เมื่อเปิดแอป",
        "Looks for the newest published release and offers it when it is newer than this build." to "ค้นหารีลีสที่เผยแพร่ล่าสุด และเสนอให้เมื่อใหม่กว่าเวอร์ชันนี้",
        "Check now" to "ตรวจสอบตอนนี้",
        "Updates come from GitHub Releases. The APK is downloaded, checked for this app and a newer build, then Android's installer asks you to confirm." to "อัปเดตมาจาก GitHub Releases ดาวน์โหลด APK ตรวจสอบว่าเป็นแอปนี้และใหม่กว่า จากนั้นตัวติดตั้ง Android จะขอให้คุณยืนยัน",
        "THIS DEVICE & ACCOUNT" to "อุปกรณ์และบัญชีนี้",
        "Dark theme" to "ธีมมืด",
        "Saved for this device and also available from the top bar." to "บันทึกสำหรับอุปกรณ์นี้และเปลี่ยนได้จากแถบด้านบนด้วย",
        "Changes are stored only on this device." to "การเปลี่ยนแปลงถูกบันทึกบนอุปกรณ์นี้เท่านั้น",
        "LANGUAGE" to "ภาษา",
        "Interface language" to "ภาษาของอินเทอร์เฟซ",
        "Changes the app's buttons, labels and messages. Product, category and shop text stays as entered." to "เปลี่ยนปุ่ม ป้าย และข้อความของแอป ข้อความสินค้า หมวดหมู่ และร้านจะคงตามที่กรอกไว้",
        "Shop settings saved." to "บันทึกการตั้งค่าร้านแล้ว",
        "The shop settings could not be saved." to "ไม่สามารถบันทึกการตั้งค่าร้านได้",
        "Shop name is required." to "ต้องระบุชื่อร้าน",
        "Check the shop settings." to "ตรวจสอบการตั้งค่าร้าน",
        "Daily bill quota must be a whole number." to "โควตาบิลต่อวันต้องเป็นจำนวนเต็ม",
        "Daily bill quota must be at least 1." to "โควตาบิลต่อวันต้องมีอย่างน้อย 1",
        "Service charge must be a number between 0 and 100." to "ค่าบริการต้องเป็นตัวเลขระหว่าง 0 ถึง 100",
        "Service charge must be between 0 and 100." to "ค่าบริการต้องอยู่ระหว่าง 0 ถึง 100",
        "VAT must be a number between 0 and 100." to "VAT ต้องเป็นตัวเลขระหว่าง 0 ถึง 100",
        "VAT must be between 0 and 100." to "VAT ต้องอยู่ระหว่าง 0 ถึง 100",

        // Folder import
        "Import from folder" to "นำเข้าจากโฟลเดอร์",
        "Each immediate subfolder becomes or maps to a category." to "โฟลเดอร์ย่อยโดยตรงแต่ละโฟลเดอร์จะกลายเป็นหรือแมปกับหมวดหมู่",
        "How the folder is read" to "วิธีอ่านโฟลเดอร์",
        "Choose a folder whose immediate subfolders are categories, for example Menu/Drinks/885100100009_Thai Iced Tea_42_glass_45_50_55.jpg. Only .jpg and .jpeg files inside those subfolders are scanned; root-level images are ignored." to "เลือกโฟลเดอร์ที่โฟลเดอร์ย่อยโดยตรงเป็นหมวดหมู่ เช่น Menu/Drinks/885100100009_Thai Iced Tea_42_glass_45_50_55.jpg ระบบจะสแกนเฉพาะไฟล์ .jpg และ .jpeg ในโฟลเดอร์ย่อยเหล่านั้น รูปที่วางไว้ในโฟลเดอร์หลักจะถูกละเว้น",
        "A missing barcode receives a stable CNN-AUTO-… barcode. Extra underscores before the three prices are repaired into the unit. Existing products are matched by barcode, preferring the same description." to "บาร์โค้ดที่ขาดจะได้รับบาร์โค้ด CNN-AUTO-… แบบคงที่ ส่วนขีดล่างที่เกินมาก่อนราคาทั้งสามจะถูกรวมเป็นหน่วย สินค้าเดิมจะจับคู่ด้วยบาร์โค้ดโดยเลือกคำอธิบายที่ตรงกันก่อน",
        "Choose folder" to "เลือกโฟลเดอร์",
        "Scanning folder…" to "กำลังสแกนโฟลเดอร์…",
        "No category subfolders with JPG images" to "ไม่พบโฟลเดอร์หมวดหมู่ที่มีรูป JPG",
        "Choose a folder whose immediate subfolders contain product JPGs. Images placed directly in the chosen folder are ignored." to "เลือกโฟลเดอร์ที่โฟลเดอร์ย่อยโดยตรงมีรูปสินค้า JPG รูปที่วางไว้ในโฟลเดอร์ที่เลือกจะถูกละเว้น",
        "Choose another folder" to "เลือกโฟลเดอร์อื่น",
        "Destination" to "ปลายทาง",
        "Update stock for existing products" to "อัปเดตสต็อกของสินค้าที่มีอยู่",
        "Use the quantity encoded in the filename. Existing products are matched by barcode; unmatched barcodes create new products." to "ใช้จำนวนที่เข้ารหัสในชื่อไฟล์ สินค้าเดิมจะจับคู่ด้วยบาร์โค้ด บาร์โค้ดที่ไม่ตรงจะสร้างสินค้าใหม่",
        "Select at least one folder with a ready JPG image to import." to "เลือกอย่างน้อยหนึ่งโฟลเดอร์ที่มีรูป JPG พร้อมนำเข้า",
        "Import folders" to "นำเข้าโฟลเดอร์",
        "Importing…" to "กำลังนำเข้า…",
        "Import more folders" to "นำเข้าโฟลเดอร์เพิ่ม",
        "Import complete" to "นำเข้าเสร็จสมบูรณ์",
        "Completed with warnings" to "เสร็จสิ้นแต่มีคำเตือน",
        "Close folder import" to "ปิดการนำเข้าโฟลเดอร์",
        "Close categories" to "ปิดหมวดหมู่",

        // Pending bills and receipts
        "Held bills" to "บิลที่พักไว้",
        "No held bills" to "ไม่มีบิลที่พักไว้",
        "Open an order on the register and choose Hold. A short note makes it easy to find here, and the selected add-ons travel with each line." to "เปิดรายการที่หน้าขายแล้วเลือกพักบิล ใส่หมายเหตุสั้น ๆ เพื่อให้หาง่ายที่นี่ ส่วนเสริมที่เลือกจะไปกับแต่ละรายการ",
        "Resume a bill to bring it back to the register with its add-ons intact." to "ทำต่อบิลเพื่อนำกลับไปที่หน้าขายพร้อมส่วนเสริมเดิม",
        "Resuming checks that every product and selected add-on is still active. A bill with a removed add-on stays here so you can inspect and delete it." to "การทำต่อจะตรวจสอบว่าสินค้าและส่วนเสริมที่เลือกยังใช้งานอยู่ หากส่วนเสริมถูกนำออก บิลจะยังอยู่ที่นี่เพื่อให้ตรวจสอบและลบได้",
        "Delete bill" to "ลบบิล",
        "View order" to "ดูรายการ",
        "Resume" to "ทำต่อ",
        "The held items and their add-ons will be discarded. Completed sales are not affected." to "รายการที่พักไว้และส่วนเสริมจะถูกลบ การขายที่เสร็จสิ้นแล้วไม่ได้รับผลกระทบ",
        "Pending bill deleted." to "ลบบิลที่พักไว้แล้ว",
        "Pending bill resumed." to "ทำต่อบิลที่พักไว้แล้ว",
        "Sale complete" to "ขายเสร็จสิ้น",
        "Paper" to "กระดาษ",
        "80 mm thermal" to "ความร้อน 80 มม.",
        "A4 sheet" to "กระดาษ A4",
        "Copy receipt" to "คัดลอกใบเสร็จ",
        "Print / PDF" to "พิมพ์ / PDF",
        "Email PDF" to "อีเมล PDF",
        "Preparing…" to "กำลังเตรียม…",
        "Email receipt" to "ส่งใบเสร็จทางอีเมล",
        "PDF attached · opens your email app · separate emails with ; or ," to "แนบ PDF · เปิดแอปอีเมล · คั่นอีเมลหลายรายการด้วย ; หรือ ,",
        "To" to "ถึง",
        "Create PDF" to "สร้าง PDF",
        "Enter at least one email address." to "กรุณากรอกอีเมลอย่างน้อยหนึ่งรายการ",
        "No email app is available to send the receipt." to "ไม่มีแอปอีเมลสำหรับส่งใบเสร็จ",
        "The receipt PDF could not be created." to "ไม่สามารถสร้าง PDF ของใบเสร็จได้",
        "The receipt PDF is empty." to "ไฟล์ PDF ของใบเสร็จว่างเปล่า",
        "The HTML receipt could not be created." to "ไม่สามารถสร้างใบเสร็จ HTML ได้",
        "The receipt could not be copied." to "ไม่สามารถคัดลอกใบเสร็จได้",
        "Receipt copied." to "คัดลอกใบเสร็จแล้ว",
        "No app available to share the receipt." to "ไม่มีแอปสำหรับแชร์ใบเสร็จ",
        "Close receipt" to "ปิดใบเสร็จ",

        // Update dialog and misc messages
        "Update available" to "มีอัปเดต",
        "Download & install" to "ดาวน์โหลดและติดตั้ง",
        "Install update" to "ติดตั้งอัปเดต",
        "Finish update" to "เสร็จสิ้นการอัปเดต",
        "Downloading…" to "กำลังดาวน์โหลด…",
        "No PowerPOS release has been published on GitHub yet." to "ยังไม่มีรีลีส PowerPOS บน GitHub",
        "Enter your username." to "กรอกชื่อผู้ใช้",
        "Wrong username or password." to "ชื่อผู้ใช้หรือรหัสผ่านไม่ถูกต้อง",
        "The pending bill could not be resumed." to "ไม่สามารถทำต่อบิลที่พักไว้ได้",
        "The pending bill could not be deleted." to "ไม่สามารถลบบิลที่พักไว้ได้",
        "Only an Administrator or Manager can import products." to "เฉพาะผู้ดูแลระบบหรือผู้จัดการเท่านั้นที่นำเข้าสินค้าได้",
        "Only an Administrator can save shop settings. You can review them here and change the theme on this device." to "เฉพาะผู้ดูแลระบบเท่านั้นที่บันทึกการตั้งค่าร้านได้ คุณสามารถดูค่าที่นี่และเปลี่ยนธีมบนอุปกรณ์นี้ได้",
        "The shop was not found." to "ไม่พบร้าน",
        "This shop is not available." to "ร้านนี้ไม่พร้อมใช้งาน",
        "This shop is not available." to "ร้านนี้ไม่พร้อมใช้งาน",
        "This shop is not available." to "ร้านนี้ไม่พร้อมใช้งาน",
        "One of the products is no longer available." to "สินค้าบางรายการไม่พร้อมจำหน่ายแล้ว",
        "Add at least one product before holding." to "เพิ่มสินค้าอย่างน้อยหนึ่งรายการก่อนพักบิล",
        "A sale can contain at most 120 lines." to "การขายหนึ่งครั้งมีได้ไม่เกิน 120 รายการ",
        "The daily bill quota for this shop has been reached." to "ถึงโควตาบิลต่อวันของร้านนี้แล้ว",
        "Choose a valid payment method." to "เลือกวิธีชำระเงินที่ถูกต้อง",
        "The bill does not contain any valid products." to "บิลไม่มีสินค้าที่ถูกต้อง",
        "That pending bill was not found." to "ไม่พบบิลที่พักไว้นั้น",
        "A product on this bill is no longer available. Delete the bill or add the product again." to "สินค้าในบิลนี้ไม่พร้อมจำหน่ายแล้ว กรุณาลบบิลหรือเพิ่มสินค้าอีกครั้ง",
        "You have 50 pending bills. Resume or delete one first." to "คุณมีบิลที่พักไว้ 50 บิล กรุณาทำต่อหรือลบบิลหนึ่งก่อน",
        "One of the add-ons could not be matched. Refresh and try again." to "ไม่สามารถจับคู่ส่วนเสริมบางรายการได้ กรุณารีเฟรชแล้วลองอีกครั้ง",
        "One of the products could not be matched. Refresh and try again." to "ไม่สามารถจับคู่สินค้าบางรายการได้ กรุณารีเฟรชแล้วลองอีกครั้ง",
        "The image could not be opened." to "ไม่สามารถเปิดรูปภาพได้",
        "The image is larger than 12 MB." to "รูปภาพมีขนาดเกิน 12 MB",
        "That file is not a readable JPG image." to "ไฟล์นั้นไม่ใช่รูปภาพ JPG ที่อ่านได้",
        "Product descriptions must be 190 characters or fewer." to "รายละเอียดสินค้าต้องไม่เกิน 190 ตัวอักษร",
        "Saving…" to "กำลังบันทึก…",
        "Save settings" to "บันทึกการตั้งค่า",
        "Save add-ons" to "บันทึกส่วนเสริม",
        "Scan barcode or QR" to "สแกนบาร์โค้ดหรือ QR",
        "Close camera scanner" to "ปิดเครื่องสแกนกล้อง",
        "Turn flashlight on" to "เปิดไฟฉาย",
        "Turn flashlight off" to "ปิดไฟฉาย",
        "Enter code manually" to "กรอกโค้ดเอง",
        "Starting camera…" to "กำลังเปิดกล้อง…",
        "Point the camera at the product barcode or QR code." to "หันกล้องไปที่บาร์โค้ดหรือ QR ของสินค้า",
        "Camera permission is needed to scan barcodes." to "ต้องอนุญาตให้ใช้กล้องเพื่อสแกนบาร์โค้ด",
        "Allow camera" to "อนุญาตให้ใช้กล้อง",
        "Open settings" to "เปิดการตั้งค่า",
        "The camera could not be started." to "ไม่สามารถเปิดกล้องได้",
        "Add by barcode" to "เพิ่มด้วยบาร์โค้ด",
        "Add products from the Products & add-ons screen. You can set prices, stock and selectable add-ons there." to "เพิ่มสินค้าได้ที่หน้าสินค้าและส่วนเสริม คุณสามารถกำหนดราคา สต็อก และส่วนเสริมที่เลือกได้ที่นั่น",
        "An add-on in the order changed. Remove and re-add that item to set its options again." to "ส่วนเสริมในรายการมีการเปลี่ยนแปลง นำรายการนั้นออกแล้วเพิ่มใหม่เพื่อกำหนดตัวเลือกอีกครั้ง",
        "An item in the order is no longer available and was removed." to "สินค้าในรายการไม่พร้อมจำหน่ายแล้วและถูกนำออก",
        "Bill held. Resume it from Pending bills." to "พักบิลแล้ว ทำต่อได้จากบิลที่พักไว้",
        "Category" to "หมวดหมู่",
        "Close add-ons" to "ปิดส่วนเสริม",
        "Close payment" to "ปิดการชำระเงิน",
        "Close product editor" to "ปิดตัวแก้ไขสินค้า",
        "Enter a valid PromptPay phone number, 13-digit national ID or 15-digit e-wallet ID." to "กรอกเบอร์ PromptPay เลขบัตรประชาชน 13 หลัก หรือ ID e-wallet 15 หลักให้ถูกต้อง",
        "Find product" to "ค้นหาสินค้า",
        "Line totals incl. base price and add-ons" to "ยอดรวมต่อบรรทัดรวมราคาฐานและส่วนเสริม",
        "Manager only" to "ผู้จัดการเท่านั้น",
        "New product photo preview" to "ตัวอย่างรูปสินค้าใหม่",
        "No products yet" to "ยังไม่มีสินค้า",
        "Nothing added yet" to "ยังไม่ได้เพิ่มรายการ",
        "Open navigation menu" to "เปิดเมนูนำทาง",
        "Order more" to "สั่งเพิ่ม",
        "Receipt note (optional)" to "หมายเหตุใบเสร็จ (ไม่บังคับ)",
        "Search, type or scan a barcode" to "ค้นหา พิมพ์ หรือสแกนบาร์โค้ด",
        "Selected folder" to "โฟลเดอร์ที่เลือก",
        "Share receipt" to "แชร์ใบเสร็จ",
        "Tap to choose" to "แตะเพื่อเลือก",
        "Tap to review" to "แตะเพื่อตรวจสอบ",
        "The folder could not be scanned." to "ไม่สามารถสแกนโฟลเดอร์ได้",
        "The folders could not be imported." to "ไม่สามารถนำเข้าโฟลเดอร์ได้",
        "The product and its add-ons disappear from the register. Held bills or reports that reference it keep their stored names, and the sale history is not changed." to "สินค้าและส่วนเสริมจะหายไปจากหน้าขาย บิลที่พักไว้หรือรายงานที่อ้างอิงสินค้านี้จะยังเก็บชื่อเดิม และประวัติการขายไม่เปลี่ยนแปลง",
        "This empty category will be permanently deleted. Sales history is kept." to "หมวดหมู่ว่างนี้จะถูกลบอย่างถาวร ประวัติการขายยังคงอยู่",
        "Try a different category or clear the search. Barcode entry also matches the product code." to "ลองหมวดหมู่อื่นหรือล้างการค้นหา การกรอกบาร์โค้ดยังค้นหาด้วยรหัสสินค้าได้",
        "Type the barcode printed on the product or receipt. Manual entry checks the same local catalogue." to "พิมพ์บาร์โค้ดที่พิมพ์บนสินค้าหรือใบเสร็จ การกรอกเองจะตรวจสอบแคตตาล็อกภายในเครื่องเดียวกัน",
        "auto barcode" to "บาร์โค้ดอัตโนมัติ",
        "filename problem" to "ปัญหาชื่อไฟล์",
        "e.g. Birthday order" to "เช่น ออเดอร์วันเกิด",
        "e.g. Table 4, no rush" to "เช่น โต๊ะ 4 ไม่รีบ",
    )

    private data class Rule(val pattern: Regex, val build: (MatchResult) -> String)

    private fun role(value: String): String = when (value) {
        "Administrator" -> "ผู้ดูแลระบบ"
        "Manager" -> "ผู้จัดการ"
        "Order taker" -> "ผู้รับออเดอร์"
        "Cashier" -> "แคชเชียร์"
        else -> value
    }

    private fun payment(value: String): String = when (value) {
        "Cash" -> "เงินสด"
        "Card" -> "บัตร"
        "QR / PromptPay" -> "QR / PromptPay"
        "Bank transfer" -> "โอนผ่านธนาคาร"
        "Other" -> "อื่น ๆ"
        else -> value
    }

    private fun tier(value: String): String = when (value) {
        "Walk-in" -> "Walk-in"
        "Member" -> "สมาชิก"
        "VIP" -> "VIP"
        else -> value
    }

    private val rules: List<Rule> = listOf(
        Rule(Regex("""(?s)^The previous run stopped\. This report helps identify the cause\.\n\n(.*)$""")) { m ->
            "การทำงานครั้งก่อนหยุดลง รายงานนี้ช่วยระบุสาเหตุ\n\n${m.groupValues[1]}"
        },
        Rule(Regex("""^(\d+) bills? today$""")) { m -> "${m.groupValues[1]} บิลวันนี้" },
        Rule(Regex("""^(Administrator|Manager|Order taker|Cashier) · (Walk-in|Member|VIP)$""")) { m ->
            "${role(m.groupValues[1])} · ${tier(m.groupValues[2])}"
        },
        Rule(Regex("""^Kotlin rewrite · (.+)$""")) { m -> "เขียนใหม่ด้วย Kotlin · ${m.groupValues[1]}" },
        Rule(Regex("""^(Walk-in|Member|VIP)$""")) { m -> tier(m.groupValues[1]) },
        Rule(Regex("""^Price (.+) base$""")) { m -> "ราคา ${m.groupValues[1]} ฐาน" },
        Rule(Regex("""^Price (.+) base \+ (.+) add-ons$""")) { m ->
            "ราคา ${m.groupValues[1]} ฐาน + ${m.groupValues[2]} ส่วนเสริม"
        },
        Rule(Regex("""^(\d+) add-ons? selected$""")) { m -> "${m.groupValues[1]} ส่วนเสริมที่เลือก" },
        Rule(Regex("""^(\d+) products? · (\d+) active add-ons?$""")) { m ->
            "${m.groupValues[1]} สินค้า · ${m.groupValues[2]} ส่วนเสริมที่เปิดใช้"
        },
        Rule(Regex("""^(\d+) products?$""")) { m -> "${m.groupValues[1]} สินค้า" },
        Rule(Regex("""^(\d+) add-ons?$""")) { m -> "${m.groupValues[1]} ส่วนเสริม" },
        Rule(Regex("""^(.+) left$""")) { m -> "เหลือ ${m.groupValues[1]}" },
        Rule(Regex("""^(.+) · No barcode$""")) { m -> "${m.groupValues[1]} · ไม่มีบาร์โค้ด" },
        Rule(Regex("""^Uncategorised · (.+)$""")) { m -> "ไม่จัดหมวดหมู่ · ${m.groupValues[1]}" },
        Rule(Regex("""^All · (\d+)$""")) { m -> "ทั้งหมด · ${m.groupValues[1]}" },
        Rule(Regex("""^Walk-in (.+?)(?: · Member (.+?))?(?: · VIP (.+))?$""")) { m ->
            buildString {
                append("Walk-in ${m.groupValues[1]}")
                if (m.groupValues[2].isNotEmpty()) append(" · สมาชิก ${m.groupValues[2]}")
                if (m.groupValues[3].isNotEmpty()) append(" · VIP ${m.groupValues[3]}")
            }
        },
        Rule(Regex("""^Charge (.+)$""")) { m -> "ชำระ ${m.groupValues[1]}" },
        Rule(Regex("""^Total due (.+)$""")) { m -> "ยอดที่ต้องชำระ ${m.groupValues[1]}" },
        Rule(Regex("""^Short by (.+)$""")) { m -> "ขาดอีก ${m.groupValues[1]}" },
        Rule(Regex("""^Change (.+)$""")) { m -> "เงินทอน ${m.groupValues[1]}" },
        Rule(Regex("""^Complete sale · (.+)$""")) { m -> "ชำระเสร็จสิ้น · ${m.groupValues[1]}" },
        Rule(Regex("""^Add to order · (.+)$""")) { m -> "เพิ่มลงรายการ · ${m.groupValues[1]}" },
        Rule(Regex("""^Remove (.+)$""")) { m -> "นำออก ${m.groupValues[1]}" },
        Rule(Regex("""^Choose add-ons for (.+)$""")) { m -> "เลือกส่วนเสริมสำหรับ ${m.groupValues[1]}" },
        Rule(Regex("""^Delete "(.+)"\?$""")) { m -> "ลบ \"${m.groupValues[1]}\"?" },
        Rule(Regex("""^Delete held bill #(\d+)\?$""")) { m -> "ลบบิลที่พักไว้ #${m.groupValues[1]}?" },
        Rule(Regex("""^Bill #(\d+)$""")) { m -> "บิล #${m.groupValues[1]}" },
        Rule(Regex("""^Product #(\d+)$""")) { m -> "สินค้า #${m.groupValues[1]}" },
        Rule(Regex("""^Receipt (.+)$""")) { m -> "ใบเสร็จ ${m.groupValues[1]}" },
        Rule(Regex("""^Category: (.+)$""")) { m -> "หมวดหมู่: ${m.groupValues[1]}" },
        Rule(Regex("""^From (.+) to (.+)$""")) { m -> "ตั้งแต่ ${m.groupValues[1]} ถึง ${m.groupValues[2]}" },
        Rule(Regex("""^(\d+) completed bills?$""")) { m -> "${m.groupValues[1]} บิลที่เสร็จสิ้น" },
        Rule(Regex("""^(\d+) bills?$""")) { m -> "${m.groupValues[1]} บิล" },
        Rule(Regex("""^(\d+) held$""")) { m -> "พักไว้ ${m.groupValues[1]}" },
        Rule(Regex("""^Qty (.+)$""")) { m -> "จำนวน ${m.groupValues[1]}" },
        Rule(Regex("""^Quantity \((.+)\)$""")) { m -> "จำนวน (${m.groupValues[1]})" },
        Rule(Regex("""^(.+) each$""")) { m -> "${m.groupValues[1]} ต่อรายการ" },
        Rule(Regex("""^Subtotal (.+)\. The discount is applied before service charge and VAT\.$""")) { m ->
            "ยอดรวมย่อย ${m.groupValues[1]} คิดส่วนลดก่อนค่าบริการและ VAT"
        },
        Rule(Regex("""^Service charge \(([\d.]+)%\)$""")) { m -> "ค่าบริการ (${m.groupValues[1]}%)" },
        Rule(Regex("""^VAT \(([\d.]+)%\)$""")) { m -> "VAT (${m.groupValues[1]}%)" },
        Rule(Regex("""^ \+ (.+) add-ons$""")) { m -> " + ${m.groupValues[1]} ส่วนเสริม" },
        Rule(Regex("""^Tick as many as you need\. Add-on prices are added together and to the (Walk-in|Member|VIP) price\.$""")) { m ->
            "เลือกได้ตามต้องการ ราคาส่วนเสริมจะถูกรวมกับราคา${tier(m.groupValues[1])}"
        },
        Rule(Regex("""^([\d.,]+) items? · (\d+) lines?$""")) { m ->
            "${m.groupValues[1]} รายการ · ${m.groupValues[2]} บรรทัด"
        },
        Rule(Regex("""^([\d.,]+) items? · held by (.+)$""")) { m ->
            "${m.groupValues[1]} รายการ · พักโดย ${m.groupValues[2]}"
        },
        Rule(Regex("""^([\d.,]+) items?$""")) { m -> "${m.groupValues[1]} รายการ" },
        Rule(Regex("""^([\d.,]+) items? · (.+)$""")) { m ->
            "${m.groupValues[1]} รายการ · ${payment(m.groupValues[2])}"
        },
        Rule(Regex("""^\+ (\d+) more lines?$""")) { m -> "+ อีก ${m.groupValues[1]} รายการ" },
        Rule(Regex("""^After (.+) discount · before service/VAT$""")) { m ->
            "หลังหักส่วนลด ${m.groupValues[1]} · ก่อนค่าบริการ/VAT"
        },
        Rule(Regex("""^Deleting this category will permanently delete (\d+) products? and any stored photos\. Sales history is kept\. This cannot be undone\.$""")) { m ->
            "การลบหมวดหมู่นี้จะลบ ${m.groupValues[1]} สินค้าและรูปภาพที่จัดเก็บไว้อย่างถาวร ประวัติการขายยังคงอยู่ และไม่สามารถย้อนกลับได้"
        },
        Rule(Regex("""^Category deleted · (\d+) products? and (\d+) photos? deleted\.$""")) { m ->
            "ลบหมวดหมู่แล้ว · ลบ ${m.groupValues[1]} สินค้าและ ${m.groupValues[2]} รูปภาพ"
        },
        Rule(Regex("""^Category deleted · (\d+) products? deleted\.$""")) { m ->
            "ลบหมวดหมู่แล้ว · ลบ ${m.groupValues[1]} สินค้า"
        },
        Rule(Regex("""^(\d+) of (\d+) selected$""")) { m -> "เลือกแล้ว ${m.groupValues[1]} จาก ${m.groupValues[2]}" },
        Rule(Regex("""^Import (\d+) folders?$""")) { m -> "นำเข้า ${m.groupValues[1]} โฟลเดอร์" },
        Rule(Regex("""^(\d+) filename problems?$""")) { m -> "${m.groupValues[1]} ปัญหาชื่อไฟล์" },
        Rule(Regex("""^…and (\d+) more$""")) { m -> "…และอีก ${m.groupValues[1]}" },
        Rule(Regex("""^(\d+) category folders? · (\d+) JPGs? · (\d+) ready$""")) { m ->
            "${m.groupValues[1]} โฟลเดอร์หมวดหมู่ · ${m.groupValues[2]} JPG · พร้อม ${m.groupValues[3]}"
        },
        Rule(Regex("""^(\d+) JPGs? · (\d+) ready(?: · (\d+) auto barcodes?)?(?: · (\d+) repaired)?(?: · (\d+) issues?)?$""")) { m ->
            buildList {
                add("${m.groupValues[1]} JPG")
                add("${m.groupValues[2]} พร้อม")
                if (m.groupValues[3].isNotEmpty()) add("${m.groupValues[3]} บาร์โค้ดอัตโนมัติ")
                if (m.groupValues[4].isNotEmpty()) add("${m.groupValues[4]} ซ่อมชื่อ")
                if (m.groupValues[5].isNotEmpty()) add("${m.groupValues[5]} ปัญหา")
            }.joinToString(" · ")
        },
        Rule(Regex("""^(\d+) products? created · (\d+) products? updated · (\d+) issues?$""")) { m ->
            "${m.groupValues[1]} สร้าง · ${m.groupValues[2]} อัปเดต · ${m.groupValues[3]} ปัญหา"
        },
        Rule(Regex("""^(\d+) new categories? · (\d+) auto barcodes?$""")) { m ->
            "หมวดหมู่ใหม่ ${m.groupValues[1]} · บาร์โค้ดอัตโนมัติ ${m.groupValues[2]}"
        },
        Rule(Regex("""^(\d+) created · (\d+) updated · (\d+) issues?(?: · (\d+) auto barcodes?)?$""")) { m ->
            buildString {
                append("${m.groupValues[1]} สร้าง · ${m.groupValues[2]} อัปเดต · ${m.groupValues[3]} ปัญหา")
                if (m.groupValues[4].isNotEmpty()) append(" · ${m.groupValues[4]} บาร์โค้ดอัตโนมัติ")
            }
        },
        Rule(Regex("""^Create / use "(.+)"$""")) { m -> "สร้าง / ใช้ \"${m.groupValues[1]}\"" },
        Rule(Regex("""^(\d+) new categories?$""")) { m -> "หมวดหมู่ใหม่ ${m.groupValues[1]}" },
        Rule(Regex("""^(\d+) auto barcodes?$""")) { m -> "บาร์โค้ดอัตโนมัติ ${m.groupValues[1]}" },
        Rule(Regex("""^Update (.+) available$""")) { m -> "มีอัปเดต ${m.groupValues[1]}" },
        Rule(Regex("""^Update (.+) downloaded$""")) { m -> "ดาวน์โหลดอัปเดต ${m.groupValues[1]} แล้ว" },
        Rule(Regex("""^GitHub release (.+) · installed (.+)$""")) { m ->
            "GitHub รุ่น ${m.groupValues[1]} · ติดตั้งอยู่ ${m.groupValues[2]}"
        },
        Rule(Regex("""^Downloading… (.+)$""")) { m -> "กำลังดาวน์โหลด… ${m.groupValues[1]}" },
        Rule(Regex("""^(\d+%) · (.+) of (.+)$""")) { m ->
            "${m.groupValues[1]} · ${m.groupValues[2]} จาก ${m.groupValues[3]}"
        },
        Rule(Regex("""^You're on the latest version \((.+)\)\.$""")) { m ->
            "คุณใช้เวอร์ชันล่าสุดแล้ว (${m.groupValues[1]})"
        },
        Rule(Regex("""^Sale (.+) completed\.$""")) { m -> "การขาย ${m.groupValues[1]} เสร็จสิ้น" },
        Rule(Regex("""^Kitchen ticket sent · (\d+) printers?\.$""")) { m ->
            "ส่งตั๋วครัวแล้ว · ${m.groupValues[1]} เครื่องพิมพ์"
        },
        Rule(Regex("""^Kitchen ticket sent to (\d+) of (\d+) printers\. Could not reach (.+)\.$""")) { m ->
            "ส่งตั๋วครัวแล้ว ${m.groupValues[1]} จาก ${m.groupValues[2]} เครื่องพิมพ์ ติดต่อ ${m.groupValues[3]} ไม่ได้"
        },
        Rule(Regex("""^Kitchen print failed\. Could not reach (.+)\.$""")) { m ->
            "พิมพ์ครัวไม่สำเร็จ ติดต่อ ${m.groupValues[1]} ไม่ได้"
        },
        Rule(Regex("""^Images backed up to Download/PowerPOS · (\d+) new files?\.$""")) { m ->
            "สำรองรูปภาพไปยัง Download/PowerPOS แล้ว · ไฟล์ใหม่ ${m.groupValues[1]}"
        },
        Rule(Regex("""^Backup ZIP saved to Download/PowerPOS · (.+)\.$""")) { m ->
            "สำรองข้อมูล ZIP ไปยัง Download/PowerPOS แล้ว · ${m.groupValues[1]}"
        },
        Rule(Regex("""^(.+) · (\d+) photos?$""")) { m ->
            "${m.groupValues[1]} · ${m.groupValues[2]} รูปภาพ"
        },
        Rule(Regex("""^Enter a valid email address: (.+)$""")) { m ->
            "กรุณากรอกอีเมลให้ถูกต้อง: ${m.groupValues[1]}"
        },
        Rule(Regex("""^An add-on for "(.+)" is no longer available\.$""")) { m ->
            "ส่วนเสริมสำหรับ \"${m.groupValues[1]}\" ไม่มีจำหน่ายแล้ว"
        },
        Rule(Regex("""^Choose no more than (\d+) add-ons for one item\.$""")) { m ->
            "เลือกส่วนเสริมได้ไม่เกิน ${m.groupValues[1]} รายการต่อสินค้าหนึ่งชิ้น"
        },
        Rule(Regex("""^(.+) must be a number\.$""")) { m ->
            "${exact[m.groupValues[1]] ?: m.groupValues[1]} ต้องเป็นตัวเลข"
        },
        Rule(Regex("""^A product can have at most (\d+) add-ons\.$""")) { m ->
            "สินค้าหนึ่งรายการมีส่วนเสริมได้ไม่เกิน ${m.groupValues[1]} รายการ"
        },
        Rule(Regex("""^Remove add-on (.+)$""")) { m -> "นำส่วนเสริม ${m.groupValues[1]} ออก" },
        Rule(Regex("""^No active product uses barcode "(.+)"\.$""")) { m ->
            "ไม่มีสินค้าที่ใช้งานอยู่ซึ่งใช้บาร์โค้ด \"${m.groupValues[1]}\""
        },
        Rule(Regex("""^The sale will be recorded as fully paid by (.+)\.$""")) { m ->
            "การขายนี้จะบันทึกว่าชำระครบแล้วด้วย${payment(m.groupValues[1])}"
        },
        Rule(Regex("""^Read-only for (.+)\.$""")) { m -> "อ่านได้อย่างเดียวสำหรับ${role(m.groupValues[1])}" },
        Rule(Regex("""^(Administrator|Manager|Order taker|Cashier) · (.+) · default (Walk-in|Member|VIP)$""")) { m ->
            "${role(m.groupValues[1])} · ${m.groupValues[2]} · ราคาเริ่มต้น ${tier(m.groupValues[3])}"
        },
        Rule(Regex("""^PowerPOS Kotlin (.+) · offline SQLite shop$""")) { m ->
            "PowerPOS Kotlin ${m.groupValues[1]} · ร้าน SQLite ออฟไลน์"
        },
    )

    fun translate(text: String): String {
        if (text.isEmpty()) return text
        val core = text.trim()
        if (core.isEmpty()) return text
        exact[core]?.let { return withCore(text, core, it) }
        for (rule in rules) {
            val match = rule.pattern.matchEntire(core) ?: continue
            return withCore(text, core, rule.build(match))
        }
        return text
    }

    private fun withCore(text: String, core: String, translated: String): String {
        if (translated == core) return text
        val start = text.indexOf(core)
        if (start < 0) return text
        return text.substring(0, start) + translated + text.substring(start + core.length)
    }
}
