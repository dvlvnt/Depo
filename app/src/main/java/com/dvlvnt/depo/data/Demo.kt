package com.dvlvnt.depo.data

/**
 * Deneme için 15 örnek ürün. Barkodları okutulunca ürün tüm bilgileriyle kendiliğinden eklenir.
 * Barkodlar "298" ile başlar (mağaza içi aralık), gerçek ürünlerle çakışmaz.
 */
object Demo {
    private fun bc(n: Int): String { val d12 = "2980000000" + "%02d".format(n); return d12 + Barcode.check(d12) }
    private fun tl(v: Int) = v * 100L

    val list: List<Product> = listOf(
        Product("", "DM-BZ-01", "Arçelik", "No-Frost Buzdolabı 560 lt", "Buzdolabı", "Inox", bc(1), tl(34000), tl(41999), 20, 2, true, "Demo ürün · 560 lt · No-Frost · E enerji sınıfı · 192 cm"),
        Product("", "DM-BZ-02", "Beko", "Çift Kapılı Buzdolabı 500 lt", "Buzdolabı", "Beyaz", bc(2), tl(26500), tl(31999), 20, 2, true, "Demo ürün · 500 lt · No-Frost · 185 cm"),
        Product("", "DM-BZ-03", "Samsung", "Gardırop Tipi Buzdolabı 617 lt", "Buzdolabı", "Siyah", bc(3), tl(58000), tl(69999), 20, 1, true, "Demo ürün · 617 lt · Su pınarı · Inverter kompresör"),
        Product("", "DM-CM-04", "Bosch", "Çamaşır Makinesi 9 kg 1400 devir", "Çamaşır makinesi", "Beyaz", bc(4), tl(27000), tl(32999), 20, 2, true, "Demo ürün · 9 kg · 1400 devir · A enerji sınıfı"),
        Product("", "DM-CM-05", "Vestel", "Çamaşır Makinesi 8 kg 1200 devir", "Çamaşır makinesi", "Beyaz", bc(5), tl(14500), tl(17999), 20, 3, true, "Demo ürün · 8 kg · 1200 devir · 15 program"),
        Product("", "DM-CM-06", "LG", "Buharlı Çamaşır Makinesi 10 kg", "Çamaşır makinesi", "Antrasit", bc(6), tl(31000), tl(37499), 20, 1, true, "Demo ürün · 10 kg · 1400 devir · Buhar · Wi-Fi"),
        Product("", "DM-BL-07", "Siemens", "Bulaşık Makinesi 5 Programlı", "Bulaşık makinesi", "Beyaz", bc(7), tl(22000), tl(26999), 20, 2, true, "Demo ürün · 13 kişilik · 5 program · Yarım yük"),
        Product("", "DM-BL-08", "Profilo", "Bulaşık Makinesi 4 Programlı", "Bulaşık makinesi", "Beyaz", bc(8), tl(15500), tl(18999), 20, 2, true, "Demo ürün · 12 kişilik · 4 program"),
        Product("", "DM-KR-09", "Arçelik", "Isı Pompalı Kurutma Makinesi 9 kg", "Kurutma makinesi", "Beyaz", bc(9), tl(29000), tl(34999), 20, 1, true, "Demo ürün · 9 kg · Isı pompalı · A++"),
        Product("", "DM-FR-10", "Beko", "Ankastre Fırın 72 lt", "Fırın", "Siyah cam", bc(10), tl(12000), tl(14999), 20, 2, true, "Demo ürün · 72 lt · Turbo fan · 8 fonksiyon"),
        Product("", "DM-OC-11", "Bosch", "Ankastre Gazlı Ocak 4 Gözlü", "Ocak", "Inox", bc(11), tl(7800), tl(9499), 20, 2, true, "Demo ürün · 4 gözlü · Doğalgaz/LPG · Döküm ızgara"),
        Product("", "DM-DV-12", "Franke", "Duvar Tipi Davlumbaz 90 cm", "Davlumbaz", "Inox", bc(12), tl(6900), tl(8499), 20, 2, false, "Demo ürün · 90 cm · 3 kademe · LED aydınlatma"),
        Product("", "DM-DD-13", "Regal", "Çekmeceli Derin Dondurucu", "Derin dondurucu", "Beyaz", bc(13), tl(15000), tl(18499), 20, 1, true, "Demo ürün · 7 çekmece · 230 lt"),
        Product("", "DM-KL-14", "Mitsubishi", "Inverter Klima 12000 BTU", "Klima", "Beyaz", bc(14), tl(28000), tl(33999), 20, 2, true, "Demo ürün · 12000 BTU · A++ · Montaj dahil değil"),
        Product("", "DM-TV-15", "Vestel", "55 inç 4K Smart Televizyon", "Televizyon", "Siyah", bc(15), tl(17000), tl(20999), 20, 2, true, "Demo ürün · 55 inç · 4K UHD · Smart TV"),
    )

    fun find(code: String) = list.firstOrNull { it.barcode == code }
}
