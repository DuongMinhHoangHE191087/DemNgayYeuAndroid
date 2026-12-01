import XCTest
@testable import InLoveIosCore

final class LoveCatalogTests: XCTestCase {

    func testCatalogDocumentDecodingAndDefaults() throws {
        let json = """
        {
            "schemaVersion": 1,
            "catalogVersion": "1.0.0",
            "taxonomy": {
                "markets": [{"id": "VN", "label": {"vi": "Việt Nam", "en": "Vietnam"}, "emoji": "🇻🇳"}]
            },
            "milestones": [
                {
                    "id": "day_100",
                    "kind": "DAY_MILESTONE",
                    "dayCount": 100,
                    "title": {"vi": "Kỷ niệm 100 ngày", "en": "100 Days"}
                }
            ],
            "giftCombos": [
                {
                    "id": "rose_lipbalm",
                    "title": {"vi": "Bó hoa hồng pastel & Son dưỡng", "en": "Pastel Roses & Lip Balm"},
                    "summary": {"vi": "Ngọt ngào và tinh tế", "en": "Sweet and thoughtful"},
                    "budgetTier": "MID_300K_800K",
                    "minVnd": 450000,
                    "maxVnd": 650000,
                    "flowerPairing": {
                        "flowerTypeId": "pastel_rose",
                        "flowerName": {"vi": "Hoa hồng pastel", "en": "Pastel Rose"},
                        "flowerMeaning": {"vi": "Tình yêu dịu dàng", "en": "Gentle love"},
                        "companionGift": {"vi": "Son dưỡng môi cao cấp", "en": "Nourishing lip balm"},
                        "whyItWorks": {"vi": "Vừa lãng mạn vừa thiết thực", "en": "Romantic and practical"}
                    },
                    "allergenTags": ["pollen"],
                    "markets": ["VN", "GLOBAL"]
                }
            ],
            "coupleItems": [],
            "diningSpots": [],
            "outingTrends": []
        }
        """

        let data = try XCTUnwrap(json.data(using: .utf8))
        let doc = try JSONDecoder().decode(LoveCatalogDocument.self, from: data)

        XCTAssertEqual(doc.schemaVersion, 1)
        XCTAssertEqual(doc.catalogVersion, "1.0.0")
        XCTAssertEqual(doc.giftCombos.count, 1)
        XCTAssertEqual(doc.giftCombos.first?.flowerPairing?.flowerTypeId, "pastel_rose")
    }

    func testCatalogMergingAndOverlayPrecedence() throws {
        let bundled = LoveCatalogDocument(
            schemaVersion: 1,
            catalogVersion: "1.0.0",
            giftCombos: [
                GiftComboItem(
                    id: "c1",
                    title: LocalizedText(vi: "Quà gốc", en: "Original"),
                    summary: LocalizedText(vi: "Tóm tắt", en: "Summary"),
                    minVnd: 100000
                )
            ]
        )

        let service = IosLoveCatalogService(overlayFileUrl: nil, bundledDoc: bundled)
        XCTAssertEqual(service.getEffectiveCatalog().giftCombos.count, 1)

        // Save custom item
        let customItem = GiftComboItem(
            id: "c2",
            title: LocalizedText(vi: "Quà tự tạo", en: "Custom Item"),
            summary: LocalizedText(vi: "Do người dùng thêm", en: "User added"),
            minVnd: 250000,
            origin: .userCustom
        )
        service.saveCustomGiftCombo(customItem)

        let effective = service.getEffectiveCatalog()
        XCTAssertEqual(effective.giftCombos.count, 2)
        XCTAssertTrue(effective.giftCombos.contains(where: { $0.id == "c2" }))

        // Delete item c1
        service.deleteItem(id: "c1")
        let afterDelete = service.getEffectiveCatalog()
        XCTAssertEqual(afterDelete.giftCombos.count, 1)
        XCTAssertEqual(afterDelete.giftCombos.first?.id, "c2")
    }

    func testAllergyHardExclusion() {
        let comboWithPollen = GiftComboItem(
            id: "flowers",
            title: LocalizedText(vi: "Bó hoa hồng", en: "Roses Bouquet"),
            summary: LocalizedText(vi: "Hoa tươi", en: "Fresh flowers"),
            allergenTags: ["pollen"]
        )
        let comboSafe = GiftComboItem(
            id: "book",
            title: LocalizedText(vi: "Sách & Đèn đọc", en: "Book & Reading Light"),
            summary: LocalizedText(vi: "An toàn không dị ứng", en: "Safe non-allergen")
        )

        let doc = LoveCatalogDocument(giftCombos: [comboWithPollen, comboSafe])
        let service = IosLoveCatalogService(overlayFileUrl: nil, bundledDoc: doc)

        // Dossier with pollen allergy
        var dossier = PartnerDossier()
        dossier.foodAndCare.allergies = ["Dị ứng phấn hoa", "pollen"]

        let query = CatalogRecommendationQuery(dossier: dossier)
        let results = service.recommendGiftCombos(query: query)

        XCTAssertEqual(results.count, 1)
        XCTAssertEqual(results.first?.item.id, "book")
    }

    func testFlowerCompanionPairingFilter() {
        let tulipPairing = GiftComboItem(
            id: "tulip_scent",
            title: LocalizedText(vi: "Hoa tulip & Nước hoa", en: "Tulips & Perfume"),
            summary: LocalizedText(),
            flowerPairing: FlowerCompanionPairing(
                flowerTypeId: "tulip",
                flowerName: LocalizedText(vi: "Hoa tulip", en: "Tulip"),
                flowerMeaning: LocalizedText(vi: "Tình yêu hoàn hảo", en: "Perfect love"),
                companionGift: LocalizedText(vi: "Nước hoa mini", en: "Mini perfume"),
                whyItWorks: LocalizedText(vi: "Phối hương hoàn hảo", en: "Perfect pairing")
            )
        )
        let rosePairing = GiftComboItem(
            id: "rose_card",
            title: LocalizedText(vi: "Hoa hồng & Thiệp", en: "Roses & Card"),
            summary: LocalizedText(),
            flowerPairing: FlowerCompanionPairing(
                flowerTypeId: "pastel_rose",
                flowerName: LocalizedText(vi: "Hoa hồng pastel", en: "Pastel rose"),
                flowerMeaning: LocalizedText(vi: "Dịu dàng", en: "Gentle"),
                companionGift: LocalizedText(vi: "Thiệp viết tay", en: "Handwritten card"),
                whyItWorks: LocalizedText(vi: "Cổ điển", en: "Classic")
            )
        )

        let doc = LoveCatalogDocument(giftCombos: [tulipPairing, rosePairing])
        let service = IosLoveCatalogService(overlayFileUrl: nil, bundledDoc: doc)

        var query = CatalogRecommendationQuery()
        query.flowerTypeId = "tulip"
        let results = service.recommendGiftCombos(query: query)

        XCTAssertEqual(results.count, 1)
        XCTAssertEqual(results.first?.item.id, "tulip_scent")
    }
}
