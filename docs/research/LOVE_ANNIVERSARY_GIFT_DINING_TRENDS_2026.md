# InLove 2026 Ready-to-Encode Reference: Anniversaries, Effortless Gift & Flower Combos, Couple Items, Dining/Outing Trends, GitHub Audit & Gemini BYOK Spec

> **Document Owner**: Deep Research Specialist (`@researcher`)  
> **Companion Strategy Plan**: [`LOVE_CATALOG_RESEARCH_PLAN.md`](./LOVE_CATALOG_RESEARCH_PLAN.md)  
> **Target Markets**: Vietnam (`VN`) & International (`US`, `EU`, `KR`, `JP`, `GLOBAL`)  
> **Verification Date**: November 2026 (live web, social media, GitHub & `ai.google.dev` docs)

---

## Summary Dataset Inventory (Ready to Encode into Layer 1 Seed / Layer 2 Remote Pack)

| Section | Entity Type | Total Records | Market Coverage |
|---|---|---:|---|
| **A.1** | Day Relationship Milestones (`7` to `3650` days) | **21** | VN + KR/CN + Global |
| **A.2** | Yearly Anniversary Themes (Years `1–15, 20, 25, 30, 50`) | **19** | Traditional + Modern + VN/Global |
| **A.3** | Vietnam Couple Occasions (Solar + Verified Lunar) | **14** | VN Core + Cultural |
| **A.4** | International Couple Occasions (KR 14th × 12 + JP + US/EU/Global) | **22** | KR (13) + JP (3) + US/EU/Global (6) |
| **B.1** | Flower + Companion Gift Pairings (*"Tặng hoa kèm theo gì đó"*) | **10** | VN + Global (w/ Why-It-Works & Safety) |
| **B.2** | Budget-Tiered Effortless Ready-to-Pick Gift Combos | **16** | 4 Tiers × VN & International |
| **B.3** | Recipient-Balanced Gift Picks (`For Her` 10 / `For Him` 10 / `For Both` 8) | **28** | VN + International |
| **C** | Couple Items (*Đồ đôi*: 11 Subtle/Minimalist + 7 Playful/Statement) | **18** | VN + KR + JP + US/EU |
| **D** | Food, Dishes, Dining Venues & Viral Outing/Dating Trends | **26** | TikTok/IG/Pinterest/Reddit/Lemon8/VN |
| **E** | GitHub Open-Source Skills, Datasets & Schema References | **8** | Clean-room architecture synthesis |
| **F** | Google Gemini Developer API Direct BYOK Technical Verification | **Full Spec** | Late-2026 endpoints, models & deprecations |
| **Total Structured Content Records (A–D)** | | **174** | 100% mapped to canonical InLove keys |

---

## Section A: Love Anniversaries, Milestones & Couple Occasions (VN & International)

> **Date Counting Rule (Locked in `AnniversaryBehaviorEngine.kt`)**: **Day 1 = `startDate`**, therefore **Day `N` falls on `startDate + (N - 1)` days**.  
> **Codebase Gap Spotted**: `AnniversaryBehaviorEngine.MILESTONE_DAYS` currently has 20 specs and is missing **`1460` (4 Years)** — included below (`milestone_1460`) for seamless addition.

### A.1 Relationship Day Milestones (21 Milestones)

| `id` | Days | Title (VN) | Title (EN) | Emotional Significance & Cultural Weight | Ideal Celebration Vibe | Prep Lead Days |
|---|---:|---|---|---|---|---|
| `milestone_7` | 7 | 7 Ngày Đầu Tiên | First 7 Days | Tuần đầu rung động, xác nhận cảm xúc mới bắt đầu (`VN/KR: Med`) | Coffee walk, sweet text, single stem rose | `1, 0` |
| `milestone_14` | 14 | 2 Tuần Bên Nhau | 2 Weeks Together | Nhịp hẹn hò đầu tiên đi vào thói quen (`Global: Low`) | Dessert date or sunset stroll | `1, 0` |
| `milestone_22` | 22 | 22 Ngày Ngọt Ngào | 22 Sweet Days | Con số "tụi mình" / *Two-Two* dễ thương từ văn hóa cặp đôi Hàn (`KR/VN: Med`) | Photo booth (*Insaengnecut*), matching drinks | `3, 1, 0` |
| `milestone_30` | 30 | 1 Tháng Yêu Nhau (30 Ngày) | 1 Month in Love (30 Days) | Cột mốc tháng đầu tiên — chuyển từ tìm hiểu sang gắn kết (`ALL: High`) | Mini bouquet + handwritten card + cozy dinner | `7, 3, 1, 0` |
| `milestone_50` | 50 | 50 Ngày Gắn Kết | 50 Days Together | Giai đoạn ngọt ngào nhất, bắt đầu hiểu gu ăn uống/sở thích (`VN/KR: Med`) | Hands-on workshop (pottery/candle) or picnic | `7, 3, 1, 0` |
| `milestone_52` | 52 | 52 Ngày Thương Nhớ | 52 Days of Affection | Gợi âm 5-2 (*Wǒ ài* / yêu thương nhẹ nhàng) (`EA/VN: Low-Med`) | Small sweet treat + voice note / playlist | `3, 1, 0` |
| `milestone_99` | 99 | 99 Ngày Bền Chặt | 99 Days Strong | Con số "trường cửu" (cửu cửu), bước đệm trước Bách Nhật (`VN/EA: Med`) | Secret teaser note preparing for Day 100 | `7, 3, 1, 0` |
| `milestone_100` | 100 | Bách Nhật Yêu (100 Ngày) | 100 Days in Love | **Cột mốc cảm xúc bùng nổ nhất giai đoạn đầu** tại VN & Hàn Quốc (`VN/KR: Core`) | Signature flower combo + subtle couple item (rings/mugs) + nice dinner | `14, 7, 3, 1, 0` |
| `milestone_200` | 200 | 200 Ngày Nồng Nàn | 200 Days of Passion | Nửa năm gắn bó sâu sắc, tin tưởng và đồng điệu (`VN/KR: High`) | Rooftop sunset dinner or weekend road trip | `14, 7, 3, 1, 0` |
| `milestone_300` | 300 | 300 Ngày Chung Đôi | 300 Days as a Couple | Chặng nước rút hướng tới tròn 1 năm, tình cảm trưởng thành (`VN/KR: High`) | Perfume workshop / vinyl bar + memory Polaroids | `14, 7, 3, 1, 0` |
| `milestone_365` | 365 | Tròn 1 Năm Yêu (365 Ngày) | 1 Year in Love (365 Days) | **Đại lễ kỷ niệm 1 năm** — đi qua trọn vẹn 4 mùa cùng nhau (`ALL: Core`) | Paper-theme keepsake + fine dining / staycation + letter | `30, 14, 7, 3, 1, 0` |
| `milestone_500` | 500 | 500 Ngày Tri Kỷ | 500 Days of Soulmates | Gần 1,5 năm — vượt qua giai đoạn trăng mật, thực sự hiểu nhau (`VN/KR: High`) | Glamping escape or home-cooked steak night | `14, 7, 3, 1, 0` |
| `milestone_520` | 520 | 520 Ngày Yêu Thương | 520 Days of Love | Đồng âm *"Wǒ ài nǐ"* (5-2-0 = Anh yêu em) cực thịnh hành Đông Á & VN (`VN/EA: High`) | Rose/Tulip bouquet + romantic 520 message + cake | `7, 3, 1, 0` |
| `milestone_730` | 730 | Tròn 2 Năm Yêu (730 Ngày) | 2 Years in Love (730 Days) | **Kỷ niệm 2 năm** — sự gắn bó vững chắc, hay bàn kế hoạch tương lai (`ALL: Core`) | Cotton/cozy staycation + subtle luxury gift + dinner | `30, 14, 7, 3, 1, 0` |
| `milestone_1000` | 1000 | 1000 Ngày Trọn Vẹn | 1000 Days Together | **Cột mốc 4 chữ số huyền thoại** (~2,7 năm), niềm tự hào lớn của cặp đôi (`ALL: Core`) | Major milestone gift (jewelry/watch/trip) + photo book | `30, 14, 7, 3, 1, 0` |
| `milestone_1095` | 1095 | 3 Năm Đồng Hành (1095 Ngày) | 3 Years Together (1095 Days) | **Kỷ niệm 3 năm** — bền bỉ và ấm áp (Chủ đề Da / Pha lê) (`ALL: Core`) | Leather accessory or crystal glassware + omakase/fine dining | `30, 14, 7, 3, 1, 0` |
| `milestone_1314` | 1314 | 1314 Ngày Trọn Đời | 1314 Days Forever | Đồng âm *"Yīshēng yīshì"* (Trọn đời trọn kiếp) (`VN/EA: High`) | Engraved keepsake / promise ring + intimate dinner | `14, 7, 3, 1, 0` |
| `milestone_1460` | 1460 | 4 Năm Đơm Hoa (1460 Ngày) | 4 Years Together (1460 Days) | **Kỷ niệm 4 năm** *(bổ sung mới)* — chín muồi, rực rỡ (Hoa & Trái cây / Lụa) (`ALL: Core`) | Silk scarf/pajamas + floral bouquet + upscale weekend getaway | `30, 14, 7, 3, 1, 0` |
| `milestone_1825` | 1825 | 5 Năm Đồng Hành (1825 Ngày) | 5 Years Together (1825 Days) | **Nửa thập kỷ yêu nhau** — nền móng vững chãi như cây cổ thụ (Gỗ) (`ALL: Core`) | Bespoke wooden keepsake/watch box + signature trip | `30, 14, 7, 3, 1, 0` |
| `milestone_2000` | 2000 | 2000 Ngày Hạnh Phúc | 2000 Days of Happiness | Hơn 5,5 năm — tri kỷ thực sự đồng hành qua nhiều cột mốc đời người (`ALL: High`) | Luxury dining or nostalgic revisit of first-date spot | `21, 14, 7, 3, 1, 0` |
| `milestone_3650` | 3650 | 10 Năm Thập Kỷ Yêu (3650 Ngày) | 10 Years Together (3650 Days) | **Một thập kỷ gắn bó** — bền bỉ không gỉ (Thiếc / Kim cương) (`ALL: Core`) | Diamond/fine jewelry + dream anniversary vacation | `30, 21, 14, 7, 3, 1, 0` |

---

### A.2 Yearly Anniversary Themes (Traditional & Modern — Years 1–15, 20, 25, 30, 50)

| Year | Traditional Material | Modern Material | Official Flower | Signature Color | Symbolism | VN Gift Adaptation | International Gift Adaptation |
|---:|---|---|---|---|---|---|---|
| **1st** | **Paper** (Giấy) | Clock (Đồng hồ) | Carnation (Cẩm chướng) | Gold / Yellow | Trang giấy mới viết tiếp câu chuyện hai người | Album ảnh Polaroid in tay, thư tay, cặp vé du lịch/concert | Custom love book, framed first-date map, minimalist watch/clock |
| **2nd** | **Cotton** (Vải bông) | China (Gốm sứ) | Cosmos / Lily of the Valley | Red / Linen White | Sợi chỉ đan xen mềm mại mà bền chặt | Set đồ ngủ cotton/linen đôi, bộ cốc gốm Bát Tràng/thủ công | Waffle hotel loungewear set, artisan ceramic espresso cups |
| **3rd** | **Leather** (Da thuộc) | Crystal / Glass (Pha lê) | Sunflower (Hướng dương) | White / Jade Green | Sự che chở, càng dùng lâu càng đẹp và mềm mại | Ví/thẻ da khắc tên, dây đồng hồ da, cặp ly pha lê vang | Monogrammed leather cardholder/weekender, crystal wine glasses |
| **4th** | **Fruit / Flowers** (Hoa & Quả) *(alt: Silk)* | Appliances (Đồ gia dụng) | Hydrangea / Geranium | Blue / Green | Tình yêu nở rộ, chín ngọt và đủ đầy | Bó cẩm tú cầu + bánh trái cây tươi / khăn lụa / máy pha cà phê mini | Lush seasonal flower subscription, silk pillowcase, espresso maker |
| **5th** | **Wood** (Gỗ) | Silverware (Đồ bạc) | Daisy (Cúc họa mi) | Pink / Blue / Wood | Rễ sâu thân vững như cây trưởng thành | Hộp nhạc gỗ khắc ảnh, đồng hồ dây/vỏ gỗ, vòng bạc đôi | Engraved walnut valet tray, wooden watch box, sterling silver band |
| **6th** | **Iron / Candy** (Sắt / Kẹo ngọt) | Wood Objects | Calla Lily (Hoa Rum) | Purple / Turquoise | Sức mạnh sắt đá kết hợp sự ngọt ngào mỗi ngày | Hộp socola thủ công Marou/Alluvia + chảo gang nấu tối cùng nhau | Artisan truffle box, Le Creuset cast-iron cookware, wood cheese board |
| **7th** | **Wool / Copper** (Len / Đồng) | Desk Sets (Bàn làm việc) | Freesia (Lan Nam Phi) | Onyx / Yellow | Ấm áp, che chở và dẫn truyền năng lượng tích cực | Khăn len cashmere đôi, đèn bàn/phụ kiện bàn làm việc da-đồng | Cashmere throw/scarf, copper Moscow Mule mugs, leather desk mat |
| **8th** | **Bronze / Pottery** (Đồng thau / Gốm) | Linens / Lace | Lilac (Tử đinh hương) | Bronze / Tourmaline | Sự hòa quyện bền chắc tạo nên vẻ đẹp riêng | Workshop nặn gốm đôi + set chăn ga linen cao cấp | Hand-thrown ceramic vase, bronze sculpture, French linen bedding |
| **9th** | **Pottery / Willow** (Gốm / Liễu) | Leather | Bird of Paradise | Terracotta | Dẻo dai, linh hoạt, uốn mình cùng vượt sóng gió | Bộ trà đạo gốm thủ công, túi/thắt lưng da thật | Japanese stoneware tea set, handcrafted leather travel bag |
| **10th** | **Tin / Aluminum** (Thiếc / Nhôm) | **Diamond Jewelry** (Kim cương) | Daffodil (Thủy tiên) | Silver / Blue | Không gỉ sét qua một thập kỷ thử thách | Nhẫn/dây chuyền kim cương tự nhiên hoặc lab-grown, vali nhôm du lịch | Diamond eternity band/studs, Rimowa-style aluminum carry-on |
| **11th** | **Steel** (Thép) | Fashion Jewelry | Tulip / Morning Glory | Turquoise | Rèn luyện qua thời gian thành tình cảm kiên cường | Đồng hồ thép không gỉ đôi, trang sức tinh tế | Stainless steel timepiece, turquoise or designer fashion jewelry |
| **12th** | **Silk / Linen** (Lụa tơ tằm) | Pearls (Ngọc trai) | Peony (Mẫu đơn) | Jade / Oyster White | Êm ái, thanh lịch và sang trọng tự nhiên | Khăn/áo ngủ lụa tơ tằm, bông tai/vòng cổ ngọc trai Phú Quốc | Mulberry silk pajama set, Akoya/freshwater pearl pendant |
| **13th** | **Lace** (Ren) | Textiles / Knitwear | Chrysanthemum *(caution in VN!)* | Citrine / White | Những chi tiết tinh xảo đan cài thành tổng thể đẹp | Áo khoác len/dệt kim cao cấp, nội y/khăn ren tinh tế *(tránh cúc trắng tang lễ)* | Fine knitwear/cashmere wrap, heirloom lace table runner |
| **14th** | **Ivory** *(symbolic cream/bone china)* | Gold Jewelry (Vàng) | Dahlia (Thược dược) | Ivory / Opal | Quý giá và thuần khiết *(luôn dùng chất liệu nhân đạo/biểu tượng)* | Trang sức vàng 14K/18K tối giản, bộ ấm trà sứ ngà | 14K/18K gold minimalist jewelry, ethical ivory-toned bone china |
| **15th** | **Crystal** (Pha lê) | Watches (Đồng hồ) | Rose (Hoa hồng) | Ruby Red | Trong suốt, phản chiếu ánh sáng rực rỡ sau 15 năm | Cặp đồng hồ Seiko/Tissot + 15 bông hồng đỏ + tối fine dining | Luxury watch pair, Baccarat/Swarovski crystal keepsake |
| **20th** | **China** (Sứ cao cấp) | Platinum (Bạch kim) | Aster (Thạch thảo) | Emerald Green | Vẻ đẹp thanh cao nhưng luôn được nâng niu giữ gìn | Trang sức bạch kim, chuyến nghỉ dưỡng resort 5 sao | Platinum band upgrade, heirloom porcelain set, emerald accent |
| **25th** | **Silver** (Đám cưới Bạc) | Silver | Iris (Diên vĩ) | Silver | Tỏa sáng rạng rỡ qua 1/4 thế kỷ | Bộ trang sức bạc/vàng trắng + tiệc kỷ niệm gia đình | Sterling silver heirloom jewelry, luxury silver-jubilee trip |
| **30th** | **Pearl** (Đám cưới Ngọc trai) | Diamond | Lily *(pet-safe check)* | Pearl Green | Kết tinh lặng lẽ theo năm tháng thành báu vật | Dây chuyền ngọc trai cao cấp + bữa tối sang trọng | Fine pearl strand or diamond accent, coastal luxury getaway |
| **50th** | **Gold** (Đám cưới Vàng) | Gold | Yellow Roses & Violets | Gold | Vinh quang, thịnh vượng và tình yêu bất diệt | Kỷ niệm vàng 24K/18K + album gia đình 50 năm | Gold heirloom jewelry + multi-generation celebration |

---

### A.3 Vietnam Core & Cultural Couple Occasions (14 Occasions)

| `id` | Date Rule | Title (VN) | Title (EN) | `coupleRelevance` | `giftExpectation` | `whoGives` | `defaultOn` | Lead Days | Cultural Taboos & Ready Gesture |
|---|---|---|---|---|---|---|---|---|---|
| `couple_anniversary` | User-defined | Kỷ niệm ngày yêu | Love Anniversary | `CORE` | `MAJOR` | `both` | `true` | `30, 14, 7, 3, 1, 0` | Không tặng vật sắc nhọn hoặc lặp y hệt quà năm ngoái không kèm thiệp mới. |
| `partner_birthday` | User-defined | Sinh nhật người thương | Partner's Birthday | `CORE` | `MAJOR` | `either` | `true` | `21, 14, 7, 3, 1, 0` | Kiểm tra dị ứng thực phẩm/hương liệu trước khi đặt bánh, mỹ phẩm; tránh đùa về tuổi. |
| `valentine` | Solar `02-14` | Lễ Tình Nhân Valentine | Valentine's Day | `CORE` | `EXPECTED` | `both` | `true` | `21, 14, 7, 3, 1, 0` | Đặt bàn sớm 2 tuần; combo hoa hồng/tulip + chocolate thủ công + thiệp tay. |
| `ram_thang_gieng` | Lunar `01-15` *(2027 = **2027-02-20** verified)* | Rằm Tháng Giêng | Lantern Full Moon | `OPTIONAL` | `SMALL` | `both` | `false` | `3, 1, 0` | Đi lễ chùa cầu bình an đầu năm cùng nhau, ăn chay nhẹ hoặc chè trôi nước. |
| `women_day_0803` | Solar `03-08` | Quốc Tế Phụ Nữ 8/3 | International Women's Day | `CORE` | `EXPECTED` | `male_to_female` | `true` | `14, 7, 3, 1, 0` | Tránh cúc trắng/vàng kiểu tang lễ; đặt hoa trước 5–7 ngày tránh kẹt giao hàng; chúc sớm buổi sáng. |
| `white_day` | Solar `03-14` | Valentine Trắng 14/3 | White Day | `RELEVANT` | `SMALL` | `either` *(trad: M→F)* | `true` | `7, 3, 1, 0` | Đáp lễ ngọt ngào bằng bánh kẹo trắng (marshmallow, socola trắng), hoa baby hoặc trà chiều. |
| `happiness_day` | Solar `03-20` | Ngày Quốc Tế Hạnh Phúc | Int'l Day of Happiness | `OPTIONAL` | `SMALL` | `both` | `false` | `3, 1, 0` | Dịp nhẹ nhàng không áp lực quà đắt: viết 3 điều khiến bạn hạnh phúc khi bên nhau. |
| `black_day_0414` | Solar `04-14` | Valentine Đen 14/4 | Black Day | `OPTIONAL` | `SMALL` | `both` | `false` | `3, 1, 0` | Gốc Hàn cho hội độc thân ăn mì tương đen (*Jjajangmyeon*), ở VN nhiều cặp đôi cũng vui vẻ rủ nhau đi ăn đồ Hàn/trà sữa đen. |
| `that_tich` | Lunar `07-07` | Lễ Thất Tịch (7/7 ÂL) | Thất Tịch Romance Day | `CORE` | `SMALL` | `both` | `true` | `7, 3, 1, 0` | Kiểm tra dị ứng đậu đỏ/sữa; cùng ăn chè đậu đỏ cầu gắn bó bền lâu và dạo tối. |
| `trung_thu` | Lunar `08-15` | Tết Trung Thu (15/8 ÂL) | Mid-Autumn Festival | `RELEVANT` | `SMALL` | `both` | `true` | `14, 7, 3, 1, 0` | Lưu ý dị ứng hạt/trứng muối trong bánh trung thu; tặng hộp bánh mini tinh tế + trà sen + dạo phố đèn lồng. |
| `vn_women_day_2010` | Solar `10-20` | Phụ Nữ Việt Nam 20/10 | Vietnamese Women's Day | `CORE` | `EXPECTED` | `male_to_female` | `true` | `14, 7, 3, 1, 0` | Dịp tặng quà lớn tương đương 8/3 & Valentine tại VN; không để sát ngày mới đặt hoa; kết hợp quà thiết thực + yếu tố lãng mạn. |
| `mens_day_1119` | Solar `11-19` | Quốc Tế Nam Giới 19/11 | International Men's Day | `RELEVANT` | `SMALL` | `female_to_male` | `true` | `7, 3, 1, 0` | Xu hướng tăng mạnh ở Gen Z VN: bạn nữ tạo bất ngờ cho bạn nam (hoa hướng dương/bó nhỏ + cà phê/ví da/bữa tối nướng). |
| `christmas_eve` | Solar `12-24` / `12-25` | Giáng Sinh (Noel) | Christmas Eve & Day | `CORE` | `EXPECTED` | `both` | `true` | `21, 14, 7, 3, 1, 0` | Đặt bàn trước 2 tuần; quà ấm áp mùa đông (khăn choàng, nến thơm, cốc đôi, pajama Noel). |
| `tet` | Lunar `01-01` | Tết Nguyên Đán | Lunar New Year (Tết) | `RELEVANT` | `SMALL` | `both` | `true` | `14, 7, 3, 1, 0` | Tránh quà mang màu tang lễ hoặc hàm ý chia ly; lì xì số đẹp (520k, 686k), chụp áo dài đôi, thăm gia đình hai bên. |

---

### A.4 International Couple Occasions (22 Occasions — KR, JP, US/EU/Global)

#### South Korea: 14th-of-Every-Month Couple Calendar (12 Days) + Pepero Day (11/11)

| `id` | Date | Title (EN / Local) | Title (VN) | `coupleRelevance` | `giftExpectation` | `whoGives` | Cultural Meaning & Ready-to-Pick Idea |
|---|---|---|---|---|---|---|---|
| `kr_diary_day` | `01-14` | Diary Day (*Daieori Dei*) | Ngày Nhật Ký (14/1) | `RELEVANT` | `SMALL` | `both` | Exchange blank planners/couple journals to mark all anniversaries & date goals for the new year. |
| `kr_valentine` | `02-14` | Valentine's Day (KR/JP style) | Valentine (Nữ tặng Nam) | `CORE` | `EXPECTED` | `female_to_male` | Women gift handmade or boutique chocolates & thoughtful presents to men. |
| `kr_white_day` | `03-14` | White Day (*Hwaiteu Dei*) | Valentine Trắng (14/3) | `CORE` | `EXPECTED` | `male_to_female` | Men reciprocate Valentine's gifts with candy, marshmallows, jewelry, or pastel bouquets. |
| `kr_black_day` | `04-14` | Black Day (*Beullaek Dei*) | Ngày Độc Thân / Mì Đen (14/4) | `OPTIONAL` | `NONE` | `both` | Singles eat *jjajangmyeon*; couples playfully wear black outfits & share Korean black-bean noodles/iced Americano. |
| `kr_rose_day` | `05-14` | Rose Day / Yellow Day (*Rojeu Dei*) | Ngày Hoa Hồng (14/5) | `CORE` | `SMALL` | `both` | Couples dress in sunny yellow/pastel accents and exchange roses (yellow or blush pink). |
| `kr_kiss_day` | `06-14` | Kiss Day (*Kiseu Dei*) | Ngày Nụ Hôn (14/6) | `RELEVANT` | `SMALL` | `both` | Romantic evening date + lip balm/lip tint gift + sweet confession or love letter. |
| `kr_silver_day` | `07-14` | Silver Day (*Silbeo Dei*) | Ngày Trang Sức Bạc (14/7) | `CORE` | `EXPECTED` | `both` | Couples exchange subtle sterling silver promise rings or bracelets and introduce partners to close friends. |
| `kr_green_day` | `08-14` | Green Day (*Geurin Dei*) | Ngày Xanh Thiên Nhiên (14/8) | `OPTIONAL` | `NONE` | `both` | Escape summer heat with a forest/botanical garden walk wearing green accents (or green matcha/picnic date). |
| `kr_photo_day` | `09-14` | Photo Day / Music Day (*Poto Dei*) | Ngày Ảnh Đôi & Âm Nhạc (14/9) | `RELEVANT` | `SMALL` | `both` | Take couple photo-booth strips (*Insaengnecut*) or 35mm film walk, print into album & swap curated playlists. |
| `kr_wine_day` | `10-14` | Wine Day (*Wain Dei*) | Ngày Rượu Vang (14/10) | `RELEVANT` | `SMALL` | `both` | Cozy autumn evening at a natural wine & tapas bar or home-cooked pasta with a shared bottle of wine. |
| `kr_pepero_day` | `11-11` | Pepero Day (*Ppeperodei*) | Ngày Bánh Que Pepero (11/11) | `CORE` | `SMALL` | `both` | Exchange decorated Pepero/Pocky snack boxes (11/11 resembles four biscuit sticks) + handwritten sticky notes. |
| `kr_movie_day` | `11-14` | Movie Day / Orange Day (*Mubi Dei*) | Ngày Điện Ảnh (14/11) | `OPTIONAL` | `NONE` | `both` | Watch an indie film at cinema or cozy home-projector movie marathon with citrus drinks/popcorn. |
| `kr_hug_day` | `12-14` | Hug Day (*Heogeu Dei*) | Ngày Trao Cái Ôm (14/12) | `RELEVANT` | `SMALL` | `both` | Beat winter chill with warm hugs, matching scarves/hand warmers, and hot chocolate walk. |

#### Japan, US, Europe & Global Couple Occasions (9 Days)

| `id` | Date Rule | Region | Title (EN / Local) | Title (VN) | `coupleRelevance` | `giftExpectation` | `whoGives` | Cultural Meaning & Ready-to-Pick Idea |
|---|---|---|---|---|---|---|---|---|
| `jp_ii_fufu` | Solar `11-22` | `JP` | Good Couple Day (*Ii Fufu no Hi* / いい夫婦の日) | Ngày Cặp Đôi Hạnh Phúc Nhật Bản | `CORE` | `EXPECTED` | `both` | Wordplay *11 (ii = good) + 22 (fufu = couple)*; peak wedding registration date; celebrate with omakase, matching chopsticks/mugs, or floral dinner. |
| `jp_christmas_eve` | Solar `12-24` | `JP` | Romantic Christmas Eve (*Kurisumasu Ibu*) | Đêm Giáng Sinh Lãng Mạn (Kiểu Nhật) | `CORE` | `MAJOR` | `both` | **Japan's #1 romantic date night of the year** (bigger than Valentine's for couples): winter illumination walk, luxury hotel dinner, strawberry shortcake. |
| `jp_tanabata` | Solar `07-07` | `JP` | Tanabata Star Festival (七夕) | Lễ Thất Tịch Nhật Bản (7/7 DL) | `RELEVANT` | `SMALL` | `both` | Write wishes on *tanzaku* paper strips, wear light summer *yukata*, enjoy evening festival walk & kakigori. |
| `us_galentines` | Solar `02-13` | `US, UK, AU, CA` | Galentine's Day | Ngày Tôn Vinh Phái Nữ / Bạn Thân | `OPTIONAL` | `SMALL` | `either` | Celebrated Feb 13 for female friendships & self-love; partners can support with brunch treat or morning flowers. |
| `us_girlfriend_day` | Solar `08-01` | `US, GLOBAL` | National Girlfriend Day | Ngày Quốc Tế Bạn Gái (1/8) | `CORE` | `SMALL` | `male_to_female` | Viral social-media couple appreciation day: surprise her with pastel flowers, favorite iced drink, photo dump & sweet note. |
| `us_boyfriend_day` | Solar `10-03` | `US, GLOBAL` | National Boyfriend Day | Ngày Quốc Tế Bạn Trai (3/10) | `CORE` | `SMALL` | `female_to_male` | Viral counterpart appreciation day: surprise him with favorite meal/coffee, small practical gift, or gaming/outing treat. |
| `us_sweetest_day` | `3rd Sat of Oct` | `US (Midwest)` | Sweetest Day | Ngày Ngọt Ngào (Thứ 7 tuần 3 tháng 10) | `RELEVANT` | `SMALL` | `both` | Kindness & romance day in the US: exchange artisan chocolates, pastries, or a small thoughtful card. |
| `global_autumn_equinox` | Solar `09-22` / `09-23` | `US, EU, GLOBAL` | Autumn Equinox / Cozy Season Kickoff | Đón Mùa Thu Ấm Áp | `OPTIONAL` | `NONE` | `both` | Major Pinterest/TikTok seasonal transition ritual: pumpkin/spiced coffee date, bookstore browse, candle-making, flannel thrift date. |
| `intl_sant_jordi_520_br` | `04-23` (ES) / `05-20` (CN) / `06-12` (BR) | `ES, CN, BR` | Sant Jordi (Book+Rose) / 520 Day / *Dia dos Namorados* | Lễ Sách & Hoa Hồng / 520 / Valentine Brazil | `CORE` | `EXPECTED` | `both` | Regional romantic peaks: **Apr 23 Catalonia** (exchange a book + a rose), **May 20 China/Asia** (520 confession & roses), **Jun 12 Brazil** (main Valentine equivalent). |

---

## Section B: Effortless Gift Combos & Flower Pairings (*"Tặng hoa bạn nữ kèm theo gì đó"*)

> **Design Goal**: Eliminate decision paralysis. Every combo gives the user: **(1) What flower/main item to buy, (2) Exact companion gift, (3) 1-sentence Handwritten Note starter, and (4) WHY it works together.**

### B.1 Master Flower + Companion Gift Pairing Matrix (10 Flower Types)

| `id` | Flower Type (VN & EN) | Color & Symbolism | Best Companion Gifts (Pick 1–2) | Handwritten Note Starter | WHY This Pairing Works (Effortless Psychology) | Safety / Taboo & Lead Time |
|---|---|---|---|---|---|---|
| `flower_pastel_rose` | **Hồng Pastel / Hồng Kem Dâu** (*Pastel / Blush Roses*) | Dịu dàng, trân trọng, lãng mạn tinh tế không quá phô trương | Minimalist silver/14K pendant necklace **OR** artisan bonbon chocolate box + handwritten card | *"Cảm ơn em vì luôn khiến những ngày bình thường của anh trở nên dịu dàng hơn."* | Hồng pastel mang thẩm mỹ Hàn Quốc thanh lịch, dễ lên ảnh; kết hợp trang sức mảnh tạo điểm neo kỷ niệm đeo mỗi ngày sau khi hoa tàn. | `allergen: pollen`; tránh số bông chẵn ở Đông Âu; lead `1d`. |
| `flower_tulip` | **Hoa Tulip** (*Korean-Style Tulips — Pink / Cream / White*) | Tình yêu chân thành, hiện đại, thanh lịch tối giản | Sheer glossy lip tint / tinted lip balm (MLBB rose shade) **OR** scented hand cream + card | *"Với anh, em luôn là điều dịu mắt và bình yên nhất."* | Tulip dáng mảnh tối giản kết hợp son dưỡng/kem tay vỏ pastel tạo cảm giác "đúng gu con gái hiện đại" mà không cần đoán size quần áo. | `allergen: pollen, fragrance`; đặt sớm 1–2 ngày để giữ bông còn búp; tránh để gần trái cây chín. |
| `flower_sunflower` | **Hoa Hướng Dương** (*Sunflowers*) | Ấm áp, tích cực, luôn hướng về nhau, tiếp thêm năng lượng | Mini bento cake (custom doodle) **OR** adorable plushie / blind-box bag charm + card | *"Cảm ơn mặt trời nhỏ của anh — mong em lúc nào cũng rạng rỡ như hôm nay."* | Sắc vàng rực rỡ hợp nàng năng động/mùa thi/chúc mừng; thêm bánh bento vẽ tay hoặc charm móc túi tăng sự đáng yêu tức thì. | **Pet-safe!** Cực hợp dịp 8/3, 20/10, 19/11 (cũng hợp tặng bạn nam!), tốt nghiệp; lead `1d`. |
| `flower_babys_breath` | **Hoa Baby Trắng / Hồng Phấn** (*Baby's Breath / Gypsophila*) | Tình yêu thuần khiết, bền bỉ (khô tự nhiên vẫn đẹp nhiều tháng) | Mini Polaroid/Instax photo album (10–20 printed couple photos) **OR** silk hair scrunchies + card | *"Những khoảnh khắc nhỏ bên em là điều anh muốn giữ mãi không phai."* | Hoa Baby có thể để khô làm decor phòng lâu dài — cặp bài trùng hoàn hảo với album ảnh kỷ niệm mang ý nghĩa "lưu giữ mãi". | Nhẹ mùi, ít gây dị ứng hương; đặt `1–2d` (thêm 1 ngày nếu in ảnh). |
| `flower_peony` | **Hoa Mẫu Đơn** (*Peonies — Blush / Coral*) | Thịnh vượng, kiêu sa, tình yêu viên mãn & nâng niu | Niche perfume discovery set (mini vials) **OR** 100% mulberry silk scarf + wax-sealed card | *"Em xứng đáng với mọi điều dịu êm và đẹp đẽ nhất."* | Mẫu Đơn có độ nở bồng bềnh sang trọng bậc nhất; đi cùng bộ chiết nước hoa hoặc khăn lụa nâng tầm thành quà đại lễ (Kỷ niệm 1 năm, Sinh nhật lớn). | Mùa cao điểm tháng 4–6 (nhập khẩu quanh năm giá cao hơn); đặt trước `3–5d`; `allergen: pollen, fragrance`. |
| `flower_hydrangea` | **Hoa Cẩm Tú Cầu** (*Hydrangeas — Sky Blue / Pastel Pink*) | Lòng biết ơn sâu sắc, sự thấu hiểu và gắn kết tròn đầy | Natural soy scented candle (wooden wick) **OR** cozy ceramic tea/coffee mug + card | *"Cảm ơn em đã luôn lắng nghe và đồng hành cùng anh qua từng ngày."* | Tán hoa tròn đầy mang cảm giác "chữa lành" (*healing*); ghép cùng nến thơm hoặc cốc trà biến buổi tối tại nhà thành không gian thư giãn chuẩn Pinterest. | Cần giữ ẩm cuống hoa tốt; `leadTime: 1–2d`; kiểm tra dị ứng mùi hương nến. |
| `flower_lily` | **Hoa Ly** (*Oriental / Casablanca Lilies — Pink / Cream*) | Thanh cao, trang trọng, hương thơm nồng nàn cổ điển | Luxury hand & body lotion set **OR** fine tea & artisanal pastry tin + card | *"Chúc cô gái thanh lịch của anh một ngày thật trọn vẹn và thư thái."* | Vẻ đẹp chín chắn, sang trọng — đặc biệt hợp người yêu thích phong cách cổ điển hoặc tặng dịp trang trọng. | **CRITICAL SAFETY**: **Cực độc với mèo (`lily_cat_toxic`)** — ẩn/cảnh báo ngay nếu `pets` trong hồ sơ! Cắt nhị vàng để tránh dính áo & giảm phấn hoa. |
| `flower_orchid` | **Lan Hồ Điệp Mini / Lan Vũ Nữ** (*Mini Phalaenopsis Orchid*) | Tinh tế, bền lâu (tươi 4–8 tuần), vẻ đẹp trưởng thành | Fine dining / High Tea experience voucher **OR** minimalist pearl earrings + card | *"Mong tình yêu của tụi mình luôn bền đẹp và dịu dàng theo năm tháng."* | Chậu lan mini để bàn làm việc tươi cả tháng không chóng tàn — ghép cùng voucher trà chiều/bữa tối tạo cả giá trị trưng bày lẫn kỷ niệm. | `leadTime: 2d`; hợp phụ nữ công sở, cặp đôi trưởng thành, kỷ niệm nhiều năm. |
| `flower_daisy_chamomile` | **Cúc Họa Mi / Cúc Tana** (*Daisies / Feverfew Chamomile*) | Ngây thơ, mộc mạc, bình yên kiểu thơ mộng | Indie novel ("Blind Date with a Book") **OR** artisan tote bag + matcha/coffee treat + card | *"Chỉ cần bình yên đi bên em mỗi cuối tuần là đủ với anh rồi."* | Cúc Tana nhỏ xinh rất được Gen Z VN ưa chuộng vì cảm giác tự nhiên không cầu kỳ; ghép với sách/đồ uống quen thuộc siêu hợp gu *slow living*. | **Lưu ý VN**: Chỉ chọn cúc tana/họa mi nhỏ bó kiểu Hàn; **tuyệt đối tránh** cúc vàng/trắng bông lớn kiểu cúng lễ! |
| `flower_preserved_handmade` | **Hoa Sáp Nghệ Thuật / Hoa Len Crochet / Hoa Khô** (*Preserved / Handmade Crochet Bouquet*) | Bền vững, giữ trọn kỷ niệm nhiều năm, không lo dị ứng phấn hoa | Custom engraved acrylic night lamp / music box **OR** handwritten "Open When" letter set | *"Bó hoa này không bao giờ tàn — giống như cách anh luôn muốn ở cạnh em."* | **Cứu tinh số 1 cho người dị ứng phấn hoa (`pollen`-safe) hoặc yêu xa (gửi ship toàn quốc)**; mang đậm giá trị tinh thần & xu hướng bền vững 2026. | `allergen-free`! Lead `2–5d` nếu đặt móc len/khắc tên riêng. |

---

### B.2 Budget-Tiered Ready-to-Pick Effortless Combos (16 Curated Combos)

#### Tier 1: Budget-Friendly (`< 300k VND` / `< $15`) — Sweet, Zero-Pressure, High Emotion
| `id` | Combo Name (VN / EN) | Components | Recipient | Interests | Love Languages | Best Occasions | Why It Hits |
|---|---|---|---|---|---|---|---|
| `combo_t1_tana_drink_card` | **Bó Cúc Tana Mini + Đồ Uống Ruột & Thiệp Tay** / *Chamomile Posy + Go-To Drink & Note* | Small Tana/Tulip 3-stem wrap + partner's exact iced coffee/matcha/milk tea + handwritten card | `HER` | `flowers_scents`, `coffee` | `WORDS_OF_AFFIRMATION`, `ACTS_OF_SERVICE` | `any`, `us_girlfriend_day`, `milestone_30`, `women_day_0803` | Proves you remember their exact drink order (ice/sugar level!) with an effortless floral touch. |
| `combo_t1_rose_bento_mini` | **1 Bông Hồng Pastel + Bánh Bento Mini** / *Single Velvet Rose + Mini Bento Cake* | 1 Korean-wrapped pastel rose + mini 10cm bento cake with playful custom doodle | `HER` | `flowers_scents`, `cooking` | `RECEIVING_GIFTS`, `WORDS_OF_AFFIRMATION` | `milestone_50`, `milestone_100`, `white_day`, `that_tich` | Hyper-photogenic Gen Z favorite under 300k; zero sizing guesswork. |
| `combo_t1_sunflower_snack_him` | **Hướng Dương 1 Bông + Cà Phê Cold Brew / Bánh Ngọt** / *Single Sunflower + Specialty Coffee & Pastry* | 1 bright sunflower + bottle of local cold brew/drip bag box + handwritten appreciation note | `HIM` | `coffee`, `flowers_scents` | `WORDS_OF_AFFIRMATION`, `ACTS_OF_SERVICE` | `mens_day_1119`, `us_boyfriend_day`, `any` | Many men never receive flowers — one cheerful sunflower + daily caffeine is unexpectedly touching. |
| `combo_t1_polaroid_letter_jar` | **10 Ảnh In Polaroid + Hũ Thư "Mở Khi..."** / *10 Printed Polaroids + "Open When" Mini Letters* | 10 curated phone photos printed Polaroid-style + fairy-light clip or 5 short sealed notes | `BOTH` | `handmade`, `cinema`, `books` | `WORDS_OF_AFFIRMATION`, `RECEIVING_GIFTS` | `couple_anniversary`, `milestone_100`, `kr_photo_day` | Highest emotional ROI per dollar; 100% allergy-safe and deeply personal. |

#### Tier 2: Everyday Sweet Spot (`300k – 800k VND` / `$15 – $40`) — Most Popular Occasion Tier
| `id` | Combo Name (VN / EN) | Components | Recipient | Interests | Love Languages | Best Occasions | Why It Hits |
|---|---|---|---|---|---|---|---|
| `combo_t2_tulip_liptint_note` | **Bó Tulip Hồng Pastel + Son Tint Dưỡng & Thiệp** / *Pastel Tulips + Glossy Lip Tint & Card* | 5–7 Korean pastel tulips + universal sheer rose/peach lip tint (Rom&nd / Dior-dupe / Glossier) + card | `HER` | `flowers_scents`, `skincare`, `fashion` | `RECEIVING_GIFTS`, `WORDS_OF_AFFIRMATION` | `valentine`, `women_day_0803`, `vn_women_day_2010`, `partner_birthday` | Safest crowd-pleaser in VN & KR: sheer tint suits every complexion, tulips bring instant elegance. |
| `combo_t2_hydrangea_candle` | **Cẩm Tú Cầu + Nến Thơm Tinh Dầu Bấc Gỗ** / *Hydrangea Bouquet + Wood-Wick Soy Candle* | Pastel blue/pink hydrangea wrap + botanical soy candle (cedar/vanilla/fig) + match jar + card | `HER` | `flowers_scents`, `skincare` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `vn_women_day_2010`, `christmas_eve`, `partner_birthday` | Creates a 40-hour relaxing home atmosphere long after the bouquet fades. |
| `combo_t2_baby_plush_charm` | **Hoa Baby Hồng + Gấu Bông / Charm Túi Blind-Box** / *Blush Baby's Breath + Plush Bag Charm* | Dried-ready blush Baby's Breath + trending mini plushie or designer bag charm + card | `HER` | `flowers_scents`, `fashion`, `handmade` | `RECEIVING_GIFTS`, `PHYSICAL_TOUCH` | `valentine`, `white_day`, `milestone_100`, `women_day_0803` | Playful, cute, clip-on-bag daily reminder of you; bouquet dries cleanly for desk decor. |
| `combo_t2_coffee_valet_him` | **Set Phin / Pour-Over Thủ Công + Khay Da Để Đồ Khắc Tên** / *Artisan Coffee Kit + Engraved Leather Valet Tray* | Specialty single-origin beans + dripper/cold-brew kit + snap-corner leather desk tray with initials | `HIM` | `coffee`, `technology`, `fashion` | `ACTS_OF_SERVICE`, `RECEIVING_GIFTS` | `partner_birthday`, `mens_day_1119`, `christmas_eve`, `couple_anniversary` | Upgrades both his morning coffee ritual and nightly desk organization without guessing clothing sizes. |

#### Tier 3: Elevated Milestone (`800k – 2M VND` / `$40 – $100`) — Birthdays, Valentine & Major Days
| `id` | Combo Name (VN / EN) | Components | Recipient | Interests | Love Languages | Best Occasions | Why It Hits |
|---|---|---|---|---|---|---|---|
| `combo_t3_rose_silver_jewelry` | **Bó Hồng Kem Dâu + Dây Chuyền / Lắc Tay Bạc 925 Tối Giản** / *Blush Roses + Minimalist 925 Silver Necklace* | 15–19 pastel roses + delicate sterling silver pendant or thin chain bracelet + handwritten letter | `HER` | `flowers_scents`, `fashion` | `RECEIVING_GIFTS`, `WORDS_OF_AFFIRMATION` | `valentine`, `partner_birthday`, `couple_anniversary`, `vn_women_day_2010` | Classic timeless upgrade: zero ring-size risk (necklaces/adjustable bracelets always fit!). |
| `combo_t3_peony_perfume_mini` | **Hoa Mẫu Đơn / Hồng Nhập + Set Nước Hoa Chiết Niche** / *Peonies + Niche Perfume Discovery Set* | Fresh peonies or garden roses + curated 3–5 mini vial discovery set (Jo Malone / Diptyque / Le Labo / local artisan) | `HER` | `flowers_scents`, `fashion`, `skincare` | `RECEIVING_GIFTS`, `PHYSICAL_TOUCH` | `partner_birthday`, `couple_anniversary`, `valentine` | Solves the "wrong scent" risk — she tries 5 luxury scents and discovers her favorite! |
| `combo_t3_him_leather_cologne` | **Ví Cardholder Da Thật + Nước Hoa Chiết Hương Gỗ** / *Minimalist Leather Cardholder + Woody Cologne Discovery* | Slim full-grain leather cardholder (engraved initials) + 10–30ml clean woody/citrus EDP + dinner voucher | `HIM` | `fashion`, `flowers_scents` | `RECEIVING_GIFTS`, `ACTS_OF_SERVICE` | `partner_birthday`, `couple_anniversary`, `christmas_eve` | Refined everyday essentials men rarely splurge on for themselves. |
| `combo_t3_workshop_bouquet_both` | **Voucher Workshop Đôi (Nước Hoa / Gốm) + Bó Hoa Nhỏ** / *Couple Workshop Voucher + Mini Welcome Bouquet* | Prepaid booking for 2 at a perfume-blending or pottery studio + small seasonal bouquet handed over at pickup | `BOTH` | `handmade`, `flowers_scents`, `cooking` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `milestone_100`, `milestone_365`, `valentine`, `couple_anniversary` | Delivers immediate unboxing delight (flowers) + shared 2-hour memory + tangible keepsake you made together. |

#### Tier 4: Signature Splurge (`2M+ VND` / `$100+`) — Yearly Anniversaries, 1000 Days & Big Celebrations
| `id` | Combo Name (VN / EN) | Components | Recipient | Interests | Love Languages | Best Occasions | Why It Hits |
|---|---|---|---|---|---|---|---|
| `combo_t4_orchid_gold_dinner` | **Hộp Hoa Nhập / Lan Hồ Điệp + Trang Sức Vàng 14K & Bữa Tối Fine Dining** / *Luxury Blooms + 14K Gold Jewelry & Tasting Menu* | Designer floral box + delicate 14K gold/pearl jewelry + pre-booked Omakase or rooftop tasting dinner | `HER` | `flowers_scents`, `fashion`, `cooking` | `RECEIVING_GIFTS`, `QUALITY_TIME` | `couple_anniversary`, `partner_birthday`, `milestone_365`, `milestone_1000` | Full sensory arc: surprise morning blooms, heirloom jewelry, unforgettable candlelit evening. |
| `combo_t4_silk_spa_staycation` | **Khăn / Đồ Ngủ Lụa Tơ Tằm + Boutique Staycation / Couples Spa** / *Mulberry Silk Set + Boutique Staycation & Spa* | 100% silk scarf or pajama set + 1-night boutique hotel/glamping staycation with couples massage & breakfast | `BOTH` | `travel`, `skincare`, `fashion` | `QUALITY_TIME`, `PHYSICAL_TOUCH`, `ACTS_OF_SERVICE` | `milestone_365`, `milestone_730`, `christmas_eve`, `jp_ii_fufu` | Restores energy together away from screens; pairs tactile luxury with undivided presence. |
| `combo_t4_him_watch_steak` | **Đồng Hồ Tối Giản / Tai Nghe Chống Ồn + Bữa Tối Steak & Vang** / *Minimalist Watch / ANC Headphones + Steakhouse Dinner* | Seiko/Tissot dress watch or Sony/Bose ANC audio + intimate steak/omakase booking *(include 1,000đ coin joke for watch in VN/EA)* | `HIM` | `technology`, `fashion`, `music` | `RECEIVING_GIFTS`, `QUALITY_TIME` | `partner_birthday`, `couple_anniversary`, `milestone_1000` | High-craft daily companion paired with his favorite celebratory meal. |
| `combo_t4_instax_trip_pack` | **Máy Ảnh Film / Instax Mini Evo + Vé Nghỉ Dưỡng Cuối Tuần** / *Hybrid Instax Camera + Weekend Getaway* | Fujifilm Instax Mini Evo + 2 film packs + pre-planned 2D1N Đà Lạt / Phú Quốc / Napa / Kyoto trip | `BOTH` | `travel`, `cinema`, `handmade` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `milestone_365`, `milestone_1000`, `couple_anniversary` | Gift immediately generates physical memories throughout the anniversary trip itself. |

---

### B.3 Recipient-Balanced Standalone Gift Picks (28 Picks — Closing the "For Him" Gap!)

| Recipient | Ready-to-Encode Curated Picks (10 Her / 10 Him / 8 Both) |
|---|---|
| **For Her (10)** | `her_silk_pillowcase_scrunchie` (Mulberry silk pillowcase & scrunchie set, T2); `her_pearl_studs_minimal` (Freshwater pearl minimalist studs, T2–T3); `her_artisan_bento_cake` (Custom Korean bento cake + letter, T1); `her_niche_handcream_balm` (Luxury hand cream & lip mask duo, T2); `her_mini_shoulder_bag` (Structured neutral mini bag, T3); `her_headspa_healing_voucher` (90-min herbal hair & head-spa session, T2); `her_acrylic_jewelry_box` (Travel velvet jewelry organizer engraved, T2); `her_cashmere_blush_scarf` (Soft pastel wool/cashmere wrap, T2–T3); `her_flower_subscription` (Monthly fresh bouquet delivery, T3–T4); `her_kindle_sleeve_book` (E-reader/book + embroidered linen sleeve, T3–T4). |
| **For Him (10)** | `him_slim_leather_cardholder` (Full-grain slim cardholder w/ monogram, T2); `him_pourover_aeropress_kit` (AeroPress / V60 specialty coffee kit, T2); `him_desk_mat_keycaps` (Wool felt desk mat / mechanical keycaps, T2); `him_woody_cologne_discovery` (Clean woody/bergamot EDP discovery set, T2–T3); `him_watch_roll_organizer` (Leather travel watch roll / strap set, T2–T3); `him_sneaker_care_kit` (Premium sneaker cleaning & shield kit, T1–T2); `him_craft_whiskey_beer_flight` (Artisan craft beer / whiskey tasting stones set, T2); `him_portable_magsafe_charger` (Sleek MagSafe power bank / GaN travel charger, T2–T3); `him_leather_belt_reversible` (Minimalist reversible dress leather belt, T3); `him_anc_earbuds_vinyl` (Wireless ANC earbuds or favorite vinyl LP, T3–T4). |
| **For Both (8)** | `both_perfume_blending_session` (2-seat custom fragrance blending workshop, T3); `both_pottery_wheel_class` (Hand-thrown ceramic mugs workshop for 2, T2–T3); `both_instax_starter_kit` (Instant camera + 20-sheet film + mini album, T3–T4); `both_coop_boardgame_snacks` (2-player co-op board game + craft snack box, T2); `both_couples_aroma_massage` (Couples aromatherapy spa session + herbal tea, T3); `both_glamping_weekend` (1-night glamping tent + BBQ dinner under stars, T4); `both_cooking_baking_class` (Handmade pasta or bento cake class for 2, T2–T3); `both_custom_starmap_photobook` (Custom star-map of first date or hardcover yearly photo book, T2). |

---

## Section C: Couple Items (*Đồ Đôi*) Catalog — Subtle/Minimalist vs. Playful/Statement (18 Items)

> **2025–2026 Market Shift**: Modern couples overwhelmingly favor **`SUBTLE_MINIMALIST`** (*Low-Key Synergy* — harmonized tonal palettes, complementary scents, hidden engravings) for public/daily wear, while reserving **`PLAYFUL_STATEMENT`** for home dates (*homsun*), vacations, and holiday photo-ops.

### C.1 Subtle / Minimalist Everyday Synergy (11 Items)

| `id` | Item Name (VN / EN) | Budget Tier | Interests | Love Languages | Best Occasions | Cultural / Style Note |
|---|---|---|---|---|---|---|
| `couple_sub_engraved_rings` | **Nhẫn Bạc / Titanium Tối Giản Khắc Ngày Yêu Mặt Trong** / *Minimalist Inside-Engraved Promise Rings* | `T2–T3` (`500k–1.8M` / `$25–$90`) | `fashion` | `RECEIVING_GIFTS`, `PHYSICAL_TOUCH` | `kr_silver_day`, `milestone_100`, `milestone_365` | Engraving hidden inside the band keeps it ultra-clean for work/school. Check `dossier.sizes.ringSize`! |
| `couple_sub_cord_silver_bracelets` | **Lắc Tay Chỉ Đỏ / Dây Dệt Charm Bạc Tối Giản** / *Minimalist Braided Cord & Silver Bar Bracelets* | `T1–T2` (`250k–650k` / `$15–$35`) | `fashion`, `handmade` | `PHYSICAL_TOUCH`, `RECEIVING_GIFTS` | `milestone_100`, `valentine`, `that_tich` | Adjustable sizing = zero size anxiety; subtle enough for both men and women. |
| `couple_sub_minimal_watches` | **Đồng Hồ Tối Giản / Dây Apple Watch Tông Xuyệt Tông** / *Coordinated Minimalist Watches or Smartwatch Bands* | `T2–T4` (`400k–4M+` / `$25–$250+`) | `fashion`, `technology` | `RECEIVING_GIFTS`, `QUALITY_TIME` | `couple_anniversary`, `milestone_365`, `milestone_1000` | **VN/EA Taboo Tip**: Clock/watch homophone caution — gently suggest exchanging a symbolic `1,000đ` coin so it feels lucky & fun! |
| `couple_sub_tonal_hoodies_linen` | **Áo Hoodie / Sơ Mi Linen Phối Tông Màu (Tonal Matching)** / *Tonal Neutral Hoodies or Linen Overshirts* | `T2–T3` (`600k–1.5M` / `$35–$80`) | `fashion` | `PHYSICAL_TOUCH`, `QUALITY_TIME` | `christmas_eve`, `global_autumn_equinox`, `travel` | Cream + Espresso or Sage + Oatmeal looks effortlessly stylish (Korean *keo-peul-look*) instead of identical graphic prints. |
| `couple_sub_neutral_sneakers` | **Giày Sneaker Tông Trung Tính Cùng Dòng** / *Coordinated Neutral Classic Sneakers* | `T3–T4` (`1.8M–4.5M` / `$90–$220`) | `fashion`, `fitness`, `travel` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `couple_anniversary`, `partner_birthday` | **VN/KR Taboo Tip**: Folk superstition about gifting shoes ("walking away") — pair with a playful `1,000đ` / `$1` coin exchange! Check `shoeSize`. |
| `couple_sub_engraved_keychains` | **Móc Khóa Da / Thẻ AirTag Khắc Tên & Tọa Độ** / *Custom Engraved Leather Keychains or AirTag Holders* | `T1–T2` (`180k–450k` / `$12–$28`) | `handmade`, `technology`, `travel` | `WORDS_OF_AFFIRMATION`, `ACTS_OF_SERVICE` | `milestone_50`, `milestone_100`, `any` | Engrave coordinates of your first date spot or anniversary date; carried literally every day. |
| `couple_sub_perfume_layering` | **Bộ Nước Hoa Đôi Layering (Gỗ + Hoa/Xạ Hương)** / *Complementary Couple Perfume Layering Duo* | `T3–T4` (`1.2M–4M+` / `$65–$220+`) | `flowers_scents`, `fashion` | `PHYSICAL_TOUCH`, `RECEIVING_GIFTS` | `valentine`, `couple_anniversary`, `partner_birthday` | Huge 2025–2026 trend (Seongsu-dong / niche houses): different bottles designed to blend into a third signature scent when you hug. |
| `couple_sub_duo_tumblers` | **Bình Giữ Nhiệt Phối Màu Đôi (Owala / Stanley / LocknLock)** / *Duo-Palette Insulated Tumblers* | `T2–T3` (`500k–1.4M` / `$30–$75`) | `coffee`, `fitness` | `ACTS_OF_SERVICE`, `QUALITY_TIME` | `any`, `us_girlfriend_day`, `us_boyfriend_day` | Pick complementary duo colors (e.g., Matcha + Cream or Matte Black + Blush); daily hydration & coffee-run companion. |
| `couple_sub_magsafe_cases` | **Ốp Điện Thoại MagSafe Tối Giản / Dây Đeo Hạt Tinh Tế** / *Minimalist MagSafe Cases or Subtle Bead Straps* | `T1–T2` (`250k–700k` / `$15–$40`) | `technology`, `fashion` | `RECEIVING_GIFTS` | `milestone_30`, `milestone_100`, `any` | Tonal silicone/leather cases with tiny monogram initials instead of bulky cartoon split-hearts. |
| `couple_sub_bond_touch` | **Vòng Tay Cảm Ứng Yêu Xa (Bond Touch / Totwoo)** / *Connected Long-Distance Touch Bracelets* | `T3–T4` (`1.8M–3.5M` / `$98–$160`) | `technology`, `travel` | `PHYSICAL_TOUCH`, `WORDS_OF_AFFIRMATION` | `valentine`, `couple_anniversary`, `milestone_365` | Tap your wrist and partner feels real-time vibration + custom color glow anywhere on Earth — #1 LDR & busy-schedule couple tech. |
| `couple_sub_passport_luggage` | **Bọc Hộ Chiếu & Tag Vali Da Khắc Tên Đôi** / *Monogrammed Leather Passport Covers & Luggage Tags* | `T2` (`350k–750k` / `$20–$45`) | `travel`, `fashion` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `couple_anniversary`, `tet`, `milestone_365` | Ideal paired with a surprise flight/hotel booking; sleek airport aesthetic. |

### C.2 Playful / Statement Matching (Home, Holidays & Photo-Ops — 7 Items)

| `id` | Item Name (VN / EN) | Budget Tier | Interests | Love Languages | Best Occasions | Why Couples Love It |
|---|---|---|---|---|---|---|
| `couple_play_hotel_pajamas` | **Đồ Ngủ Pajama Waffle / Lụa / Flannel Đôi** / *Cozy Hotel-Style Waffle or Holiday Flannel Pajamas* | `T2–T3` (`500k–1.4M` / `$30–$80`) | `fashion`, `skincare` | `PHYSICAL_TOUCH`, `QUALITY_TIME` | `christmas_eve`, `tet`, `milestone_730` | Korean *homsun* home-date staple; feels luxurious for movie nights, staycations, and Christmas morning photos. |
| `couple_play_ceramic_mugs` | **Cặp Cốc Gốm Vẽ Tay / Tự Nặn Ở Workshop** / *Hand-Painted or Pottery-Made Couple Mugs* | `T1–T2` (`200k–550k` / `$15–$35`) | `coffee`, `handmade` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `milestone_100`, `christmas_eve`, `jp_ii_fufu` | Cozy daily morning ritual; even more meaningful if painted/thrown together. |
| `couple_play_journal_polaroid` | **Sổ Tay 365 Câu Hỏi Cặp Đôi & Album Polaroid** / *Couple Guided Question Journal & Instax Memory Album* | `T1–T2` (`200k–500k` / `$15–$30`) | `books`, `cinema`, `handmade` | `WORDS_OF_AFFIRMATION`, `QUALITY_TIME` | `kr_diary_day`, `kr_photo_day`, `milestone_365` | Turns anniversaries into an interactive ritual you flip back through years later. |
| `couple_play_caps_scarves` | **Mũ Lưỡi Trai / Khăn Len Dệt Đôi Mùa Đông** / *Coordinated Streetwear Caps or Winter Knit Scarves* | `T1–T2` (`300k–750k` / `$18–$45`) | `fashion`, `travel`, `fitness` | `PHYSICAL_TOUCH`, `QUALITY_TIME` | `kr_hug_day`, `christmas_eve`, `global_autumn_equinox` | Playful for weekend road trips, Đà Lạt / Seoul winter walks, and candid couple reels. |
| `couple_play_slippers_masks` | **Dép Bông Đi Trong Nhà & Bịt Mắt Ngủ Lụa Đôi** / *Plush Home Slippers & Silk Sleep Mask Duo* | `T1–T2` (`220k–500k` / `$14–$30`) | `skincare`, `handmade` | `ACTS_OF_SERVICE`, `PHYSICAL_TOUCH` | `christmas_eve`, `any`, `milestone_200` | Adorable low-budget move-in or sleepover upgrade. |
| `couple_play_vinyl_coasters` | **Đế Lót Ly Đĩa Than / Khung Nhạc Spotify Đôi** / *Paired Mini Vinyl Coasters or Custom Song Plaque* | `T1` (`150k–300k` / `$10–$22`) | `music`, `coffee`, `handmade` | `WORDS_OF_AFFIRMATION`, `RECEIVING_GIFTS` | `kr_photo_day`, `milestone_50`, `valentine` | Features "our song" scannable code — nostalgic desk decor for music-loving couples. |
| `couple_play_embroidered_tote` | **Túi Tote Thêu Chữ / Hình Thú Cưng Của Hai Đứa** / *Custom Embroidered Canvas Tote Bags (Pet / Inside Joke)* | `T1–T2` (`250k–550k` / `$15–$32`) | `handmade`, `pets`, `books` | `RECEIVING_GIFTS`, `WORDS_OF_AFFIRMATION` | `any`, `us_girlfriend_day`, `milestone_100` | Practical for farmer's market runs, bookstore dates, and weekend beach trips. |

---

## Section D: Food, Dishes, Dining Venues & Viral International/VN Outing Trends (26 Complete Entries)

> Every entry below blends real 2025–2026 trends across **TikTok, Instagram Reels, Pinterest, Reddit (`r/DateIdeas`), Lemon8, Xiaohongshu (RED), and VN couple guides** — ready to encode as `DINING_FOOD` or `OUTING_TREND` records.

| `id` | Domain | Trend / Venue Name (VN & EN) | Social Trend Source | Signature Food / Dish Pairings (VN & Int'l) | Ambience & Reservation / Prep Tips | Dietary / Allergy Tags | `interestKeys` | `loveLanguages` | Budget | Best Occasions |
|---|---|---|---|---|---|---|---|---|---|---|
| `trend_az_date_challenge` | `OUTING_TREND` | **Thử Thách Hẹn Hò A–Z** / *A–Z Alphabet Date Challenge* | TikTok, Pinterest | Match food to letter (A: *Ăn ốc / Artisanal gelato*, B: *Bánh mì / Brunch*, C: *Cà phê trứng / Crepes*, R: *Ramen*) | Playful & spontaneous; draw a letter jar on Friday, alternate planning weeks to eliminate "ăn gì cũng được". | `flexible` | `cooking`, `travel`, `gaming` | `QUALITY_TIME`, `ACTS_OF_SERVICE` | `T1–T2` | `any`, `kr_diary_day` |
| `trend_color_coded_date` | `OUTING_TREND` | **Hẹn Hò Theo Bảng Màu (Color-Coded Date)** / *Color-Coded Outfit & Food Date* | TikTok, Xiaohongshu, Lemon8 | Matcha & Cream (matcha latte, panna cotta, pesto pasta) OR Berry Red (hibiscus tea, strawberry cake, bolognese) | Hyper-photogenic aesthetic; pick 1 duo-tone color palette the night before, buy each other 1 mini snack & drink in that exact color! | `dairy`, `caffeine` | `fashion`, `coffee`, `cinema` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `T1–T2` | `any`, `kr_rose_day`, `kr_green_day` |
| `trend_progressive_dinner` | `DINING_FOOD` | **Bữa Tối 3 Chặng Khám Phá Phố** / *3-Course Progressive Dinner Hop* | TikTok, Reddit, Lemon8 | **Stop 1 (Appetizer)**: Fresh oysters / spring rolls / tapas → **Stop 2 (Main)**: Handmade pasta / bun cha / ramen → **Stop 3 (Dessert)**: Gelato / chè / tiramisu | Dynamic walkable neighborhood (Quận 1/Thảo Điền, Phố Cổ/Tây Hồ, Soho, Seongsu); walking between stops sparks great conversation & flash photos. Reserve Stop 2 ahead. | `seafood`, `gluten`, `dairy` | `cooking`, `travel` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2–T3` | `couple_anniversary`, `valentine`, `any` |
| `trend_thrift_outfit_swap` | `OUTING_TREND` | **Thử Thách Chọn Đồ 2hand 300k / $25 Cho Nhau** / *$25 / 300k Thrift Outfit Pick Swap* | TikTok, Instagram Reels | Post-swap iced specialty coffee + bánh mì / street tacos wearing each other's picked outfit | Hilarious, low-ego bonding; set 30-min timer & strict budget cap in a vintage/thrift shop, reveal outfits together, then grab dinner in them! | `none` | `fashion`, `gaming`, `cinema` | `QUALITY_TIME`, `WORDS_OF_AFFIRMATION` | `T1–T2` | `any`, `global_autumn_equinox` |
| `trend_sunset_picnic` | `OUTING_TREND` | **Picnic Hoàng Hôn Giờ Vàng** / *Sunset Golden-Hour Picnic* | Pinterest, VN Couple Pages, KR Han River | Cold cuts & cheese board, baguette, seasonal berries/grapes, bánh ngọt, sparkling cider or chilled rosé (VN: trà trái cây, gà rán/kimbap) | Golden hour 16:30–18:30 at riverside park/beach (Thảo Điền, Công viên Yên Sở, Han River, local park). Prep: woven mat, wet wipes, bug spray, mini speaker, trash bag. | `dairy`, `gluten`, `alcohol`, `nuts` | `travel`, `cooking`, `fitness`, `pets` | `QUALITY_TIME`, `PHYSICAL_TOUCH`, `ACTS_OF_SERVICE` | `T1–T2` | `milestone_50`, `kr_green_day`, `us_girlfriend_day` |
| `trend_pottery_workshop` | `OUTING_TREND` | **Workshop Nặn Gốm Thủ Công Đôi** / *Pottery Wheel & Ceramic Studio Date* | Instagram, TikTok, VN Editorial | Herbal iced tea & butter cookies at studio → cozy phở/udon or café nearby afterward | Tactile, calm, zero eye-contact pressure (*healing date*). Book 3–5 days ahead (weekends fill fast); trim nails short & wear sleeves that roll up! Firing takes 2–3 weeks (built-in 2nd pickup date!). | `none` | `handmade`, `coffee` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2–T3` | `milestone_100`, `valentine`, `couple_anniversary` |
| `trend_tufting_workshop` | `OUTING_TREND` | **Workshop Thêu Thảm Len Tufting** / *Rug Tufting / Punch-Needle Studio* | TikTok, Xiaohongshu, VN Gen Z | Milk tea / fruit tea break + celebratory BBQ/noodles afterward (tufting works up an appetite!) | Energetic teamwork test (2.5–4 hrs); agree on a cute 2-color design (pet face, heart, abstract waves) beforehand & book 5–7 days early. | `none` | `handmade`, `gaming`, `pets` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `T3` | `milestone_200`, `partner_birthday`, `any` |
| `trend_perfume_candle_lab` | `OUTING_TREND` | **Workshop Pha Chế Nước Hoa / Nến Thơm Đôi** / *Custom Perfume-Blending or Candle Lab* | VN (NOTE Scent Lab), KR Seongsu, TikTok | Light macaron / sparkling botanical tea during or after blending | Intimate sensory discovery — each person blends a signature scent *for the other* and names the bottle! Book 3–7 days ahead; avoid wearing heavy perfume before arriving. | `fragrance` | `flowers_scents`, `handmade`, `skincare` | `RECEIVING_GIFTS`, `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2–T3` | `valentine`, `women_day_0803`, `vn_women_day_2010`, `couple_anniversary` |
| `trend_vinyl_listening_cafe` | `DINING_FOOD` | **Quán Cà Phê / Bar Nghe Đĩa Than Vinyl** / *Vinyl Listening Café / Hi-Fi Bar* | Lemon8, Xiaohongshu, JP/KR/VN | Hand-drip pour-over coffee, cold brew tonic, Japanese whisky highball or yuzu mocktail + burnt Basque cheesecake | Warm wood, low amber lighting, side-by-side counter seating. Flip through jazz/city-pop/90s R&B crates and pick an album together; keep voices soft & phones away. | `caffeine`, `dairy`, `alcohol` | `music`, `coffee` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2` | `kr_photo_day`, `any`, `milestone_300` |
| `trend_bookstore_specialty_coffee` | `OUTING_TREND` | **Hiệu Sách Độc Lập + Cà Phê Specialty** / *Indie Bookstore + Specialty Coffee Date* | Pinterest, TikTok, Reddit | Pour-over / matcha latte / salted cream coffee + flaky croissant or canelé | Slow-living calm: spend 20 min secretly picking a book (under 200k/$15) for your partner with a sticky note inside the cover, then swap over coffee! | `caffeine`, `gluten`, `dairy` | `books`, `coffee` | `WORDS_OF_AFFIRMATION`, `QUALITY_TIME` | `T1–T2` | `global_autumn_equinox`, `intl_sant_jordi_520_br`, `any` |
| `trend_omakase_counter` | `DINING_FOOD` | **Bữa Tối Omakase / Quầy Bếp Trưởng** / *Intimate Omakase / Chef's Counter* | Instagram, VN Luxury Guides, JP | 12–18 seasonal courses: chawanmushi, dry-aged sashimi, otoro/uni nigiri, handroll, miso soup, melon/matcha dessert + sake/green tea | Elevated zero-decision dining; sitting side-by-side watching the chef eliminates awkward silences. **Book 7–14 days ahead**; declare shellfish/raw-fish allergies upon booking! | `seafood`, `shellfish`, `soy`, `alcohol` | `cooking`, `travel` | `QUALITY_TIME`, `ACTS_OF_SERVICE` | `T4` | `couple_anniversary`, `milestone_365`, `milestone_1000`, `jp_ii_fufu`, `partner_birthday` |
| `trend_natural_wine_tapas` | `DINING_FOOD` | **Quán Rượu Vang Tự Nhiên & Tapas** / *Natural Wine & Small Plates Bar* | Lemon8, Instagram, EU/US/VN | Burrata & roasted heirloom tomatoes, sourdough + whipped butter, beef tartare or grilled octopus, cold cuts, chilled orange/natural red wine (or botanical zero-proof) | Candlelit, buzzy yet intimate sharing plates encourage leaning close. Book window/corner table 2–4 days ahead; bring 3 couple conversation prompts. | `alcohol`, `dairy`, `gluten`, `seafood` | `cooking`, `music` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T3` | `kr_wine_day`, `valentine`, `couple_anniversary` |
| `trend_rooftop_sunset_dining` | `DINING_FOOD` | **Ăn Tối Rooftop Ngắm Hoàng Hôn & Thành Phố** / *Rooftop Sunset Dining & Sky Lounge* | VN Guides (HN/HCMC), Instagram | Pan-seared salmon or ribeye steak, truffle fries, passionfruit/lychee signature cocktails & mocktails, lava cake | **Golden tip: Book 17:00–17:30** so you watch twilight turn into city lights! Mention anniversary on reservation for complimentary table candle/dessert. Check weather backup. | `alcohol`, `dairy`, `seafood` | `cooking`, `travel`, `cinema` | `QUALITY_TIME`, `WORDS_OF_AFFIRMATION` | `T3–T4` | `valentine`, `couple_anniversary`, `partner_birthday`, `christmas_eve` |
| `trend_hidden_speakeasy` | `DINING_FOOD` | **Hidden Speakeasy Cocktail Bar** / *Secret-Door Speakeasy Bar* | TikTok, Instagram, VN/US/JP | Bespoke off-menu cocktails (tailored to your partner's favorite fruit/tea/floral notes) or craft zero-proof mocktails + spiced nuts / truffle bites | Finding the secret door (vintage phone booth, bookcase, laundromat) is half the thrill! Dim warm lighting & jazz/lo-fi; DM/reserve 1–2 days early for cozy 2-seater booth. | `alcohol`, `nuts` | `music`, `cinema`, `cooking` | `PHYSICAL_TOUCH`, `QUALITY_TIME` | `T3` | `valentine`, `milestone_200`, `any` |
| `trend_home_pasta_steak` | `DINING_FOOD` | **Đêm Tự Nấu Mì Ý Tươi / Bít Tết Tại Nhà** / *Home-Cooked Handmade Pasta or Steak Night* | TikTok, Pinterest, Reddit | Pan-seared ribeye w/ garlic-rosemary butter OR creamy truffle mushroom/vodka pasta, Caesar salad, garlic bread, tiramisu, sparkling grape juice/red wine | Ultimate *Acts of Service* romance: dim lamps, taper candles, linen napkins, jazz playlist, zero restaurant crowds. Prep ingredients & clean as you go! | `dairy`, `gluten`, `beef`, `alcohol` | `cooking`, `music` | `ACTS_OF_SERVICE`, `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2` | `valentine`, `couple_anniversary`, `vn_women_day_2010`, `christmas_eve` |
| `trend_farmers_market_cook` | `OUTING_TREND` | **Đi Chợ Sáng / Chợ Nông Sản + Nấu Ăn Chung** / *Morning Farmer's Market + Cook-Together* | Reddit (`r/DateIdeas`), Pinterest | Fresh local produce, 1 "mystery ingredient" you've never cooked before, crusty artisan bread, fresh herbs & seasonal flowers → cook brunch/lunch at home | Wholesome morning-to-afternoon *slow living* date; boosts teamwork and costs half a restaurant meal. Bring reusable tote bags & cash. | `flexible` | `cooking`, `fitness`, `flowers_scents` | `QUALITY_TIME`, `ACTS_OF_SERVICE` | `T1–T2` | `any`, `global_autumn_equinox`, `milestone_500` |
| `trend_late_night_izakaya_ramen` | `DINING_FOOD` | **Tour Đêm Izakaya & Mì Ramen Quầy Bar** / *Late-Night Izakaya & Ramen Counter Crawl* | Reddit, TikTok, JP/VN | Round 1: Charcoal yakitori skewers, crispy gyoza, edamame, cold highball/oolong tea → Round 2: Rich tonkotsu/shoyu ramen & soft-boiled ajitama egg | Moody, comforting, shoulder-to-shoulder counter seating feels like a Tokyo mini-vacation without formal stiffness. Great after a movie or rainy evening! | `soy`, `gluten`, `pork`, `seafood`, `alcohol` | `cooking`, `travel`, `cinema` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2` | `any`, `mens_day_1119`, `us_boyfriend_day`, `black_day_0414` |
| `trend_museum_film_walk` | `OUTING_TREND` | **Bảo Tàng / Triển Lãm Nghệ Thuật + Dạo Phố Máy Film** / *Museum / Art Gallery + Film Camera Walk* | Pinterest, Lemon8, Instagram | Post-gallery iced matcha/cà phê sữa đá + bánh mì / croissant while debriefing favorite exhibits | Buy 1 disposable or 35mm film roll (24–36 shots) and take candid unposed photos of each other. Developing scans 1 week later creates a built-in mini 2nd date! | `none` | `cinema`, `books`, `handmade` | `QUALITY_TIME`, `WORDS_OF_AFFIRMATION` | `T1–T2` | `kr_photo_day`, `any`, `milestone_100` |
| `trend_botanical_garden` | `OUTING_TREND` | **Dạo Vườn Bách Thảo / Nhà Kính Nhiệt Đới** / *Botanical Garden / Conservatory Stroll* | Pinterest, Reddit, Global | Iced floral tea, fresh fruit tart, or greenhouse café brunch | Lush greenery lowers stress immediately; easy slow pace for deep talks & gorgeous sunlit photos. Wear comfy shoes & check pollen allergies. | `pollen` | `flowers_scents`, `travel`, `fitness` | `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T1` | `kr_green_day`, `any`, `milestone_30` |
| `trend_glamping_staycation` | `OUTING_TREND` | **Glamping Cắm Trại Sang Chảnh / Boutique Staycation** / *Glamping Retreat or Boutique Staycation* | VN (Đà Lạt/Sóc Sơn/Hồ Trị An), IG, JP | Evening charcoal BBQ grill, s'mores over campfire, morning drip coffee + hot breakfast with mountain/lake mist view | Zero-hassle nature escape (AC tent, real mattress, private deck). **Book 14–21 days ahead** for weekends/holidays; pack light jacket & portable power bank. | `smoke_sensitive` | `travel`, `fitness`, `music` | `QUALITY_TIME`, `PHYSICAL_TOUCH`, `ACTS_OF_SERVICE` | `T4` | `milestone_365`, `milestone_500`, `couple_anniversary`, `christmas_eve` |
| `trend_high_tea_afternoon` | `DINING_FOOD` | **Tiệc Trà Chiều Phong Cách Châu Âu** / *Retro High Tea / Afternoon Tea Lounge* | VN 5-Star Hotels, Pinterest, UK/JP | 3-tier stand: cucumber/smoked salmon finger sandwiches, warm scones w/ clotted cream & berry jam, macarons, fruit tarts + fragrant loose-leaf oolong/earl grey | Dressed-up whimsical daytime elegance (14:00–17:00) — ideal when evenings are busy! Reserve 3–5 days ahead & request window seat + dietary swaps (no seafood/nuts). | `dairy`, `gluten`, `nuts`, `seafood`, `caffeine` | `coffee`, `fashion`, `cooking` | `QUALITY_TIME`, `RECEIVING_GIFTS` | `T3` | `women_day_0803`, `vn_women_day_2010`, `white_day`, `us_galentines` |
| `trend_acoustic_live_cafe` | `OUTING_TREND` | **Đêm Nhạc Acoustic Trịnh / Indie Ấm Cúng** / *Intimate Acoustic Live-Music Café* | VN Couple Pages, IG | Warm ginger-honey tea, hot cocoa, craft fruit cocktail or light tiramisu | Soft candlelight & live guitar/vocals. Pro move: message the venue or band in advance to **dedicate your partner's favorite love song** live! | `caffeine`, `alcohol` | `music`, `coffee` | `WORDS_OF_AFFIRMATION`, `QUALITY_TIME`, `PHYSICAL_TOUCH` | `T2` | `valentine`, `christmas_eve`, `milestone_200`, `that_tich` |
| `trend_boardgame_cafe` | `OUTING_TREND` | **Quán Board Game / Đêm Chiến Thuật Đôi** / *Board Game Café / Co-Op Strategy Night* | Reddit, VN Gen Z | Loaded fries, honey-butter wings, iced peach tea / milk tea (non-greasy finger snacks recommended!) | Playful spark & laughter; mix 1 cooperative game (*Codenames Duet*, *Sky Team*, *It Takes Two* vibe) + 1 light competitive game (*Patchwork*, *Splendor Duel*). | `gluten`, `dairy` | `gaming`, `coffee` | `QUALITY_TIME`, `WORDS_OF_AFFIRMATION` | `T1–T2` | `any`, `us_boyfriend_day`, `mens_day_1119` |
| `trend_baking_bento_class` | `OUTING_TREND` | **Lớp Học Làm Bánh / Trang Trí Bánh Bento Đôi** / *Couple Baking or Bento Cake Decorating Class* | VN (HN/HCMC Studios), KR, TikTok | Take home your own custom strawberry shortcake / Korean bento cake / chewy chocolate-chip cookies + iced milk/tea | Fun teamwork challenge: one bakes/whips, the other pipes cute messages for each other! Book 3–5 days ahead; check egg/dairy/nut allergies. | `dairy`, `gluten`, `eggs`, `nuts` | `cooking`, `handmade` | `QUALITY_TIME`, `ACTS_OF_SERVICE`, `RECEIVING_GIFTS` | `T2–T3` | `partner_birthday`, `valentine`, `milestone_100`, `us_sweetest_day` |
| `trend_vn_hotpot_bbq` | `DINING_FOOD` | **Lẩu / Nướng Than Hoa Ấm Áp Mùa Mưa** / *Cozy Vietnamese/Asian Hotpot & Charcoal BBQ* | VN Everyday Couple Culture | Lẩu nấm/Thái chua cay/bò nhúng dấm, ba chỉ bò nướng sốt tiêu đen, rau tươi, trà tắc mật ong hoặc bia/soju nhẹ | Ultimate comfort bonding (especially rainy nights, Thu/Đông, or post-workweek decompress). Pick private/booth seating with good smoke extraction; check spicy/seafood limits! | `seafood`, `spicy`, `soy`, `peanuts` | `cooking` | `QUALITY_TIME`, `ACTS_OF_SERVICE` | `T2` | `any`, `that_tich`, `trung_thu`, `mens_day_1119` |
| `trend_healing_headspa_tea` | `OUTING_TREND` | **Gội Đầu Dưỡng Sinh / Spa Đôi + Trà Thảo Mộc** / *Healing Herbal Head-Spa / Couples Massage + Tea* | VN Wellness Trend, TikTok, JP/KR | Complimentary warm lotus/chrysanthemum herbal tea, ginger candies, light fruit platter afterward | Deep *healing* decompression for overworked couples — soothing scalp/shoulder massage side-by-side leaves both glowing & relaxed. Book 2–4 days ahead; confirm essential-oil allergies. | `fragrance` | `skincare`, `fitness` | `PHYSICAL_TOUCH`, `ACTS_OF_SERVICE`, `QUALITY_TIME` | `T2–T3` | `women_day_0803`, `vn_women_day_2010`, `partner_birthday`, `milestone_500` |

---

## Section E: GitHub Open-Source Skills, Datasets & Dynamic Schema Audit

> **Clean-Room Policy**: All repositories below were audited via web search for architectural patterns, taxonomy coverage, and JSON schema ergonomics. **No third-party copyrighted text, datasets, or code were cloned or copied verbatim.** Every record in Sections A–D is original, cleanly structured data authored for InLove.

| GitHub Reference / Standard | Category | What It Does Well | Concrete Architectural Lesson Adopted for InLove |
|---|---|---|---|
| **`realJerryKing/gift-recommender`** | AI Gift Decision Skill | Models gift appropriateness across **30+ holidays × 17 scenarios**, explicitly factoring relationship dynamics, budget boundaries, and cultural taboos. | Reinforced our 3-axis occasion profile (`coupleRelevance`, `giftExpectation`, `whoGives`), strict taboo concepts, and scenario-aware prompt framing in `AiPromptBuilder`. |
| **`faizanshoukat5/sweet-couple-tales`** | Couple App & Date Generator | Combines category-filtered Date Ideas Generator, shared anniversary calendar, couple quizzes, and **local JSON export/backup**. | Validated storing InLove's Layer 3 User Custom Overlay + AI-Saved ideas as clean, portable local JSON (exportable/backup-friendly without touching Room schemas). |
| **`Navaneeth223/timeless-love-anniversary-app`** | Anniversary Web App | Demonstrates local-first draft saves + clean **JSON import/export** for timelines and milestones. | Inspired atomic local-first JSON persistence with schema versioning (`schemaVersion: 1`) for seamless forward migration. |
| **`lennystepn-hue/giftmakr`** | AI Gift Quiz Platform | Uses an 8-step structured context intake (recipient, occasion, budget, interests, hobbies) before calling an LLM. | Maps cleanly onto InLove's existing `PartnerDossier` + `AiGiftRequest`, ensuring BYOK Gemini Q&A pre-attaches anonymized dossier context automatically without forcing repetitive typing. |
| **`Guoxuan99/Giftopedia`** | ML Partner Gift Recommender | Survey-driven partner feature vectors (tastes, budget, relationship traits) scored deterministically. | Validates our hybrid approach: deterministic offline ranking (`SmartRuleGiftAdvisor` + Catalog Scorer) as instant free baseline + optional BYOK Gemini for creative tailoring. |
| **`datasets/speed-dating`** | Structured Compatibility Dataset | Clean tabular encoding of shared interests and activity alignment. | Confirmed keeping `interestKeys` normalized to a small canonical set (InLove's 14 keys) avoids sparse tag fragmentation in filtering. |
| **`Nager.Date` & `eu-holidays-data` / `date-holidays`** | Open Holiday JSON Schemas | Standardized ISO 3166-1 alpha-2 `iso`, `date` (ISO 8601), `name`, `localName`, `type`, `nationalHoliday`, and regional `subdivisionCodes`. | Directly shaped our `CatalogPackEnvelope` region-scoping (`regions: ["VN"]`, `["KR"]`, `["JP"]`, `["US"]`) and separation of stable `id` from localized display titles. |
| **`jdorfman/awesome-json-datasets` & `SKILL.md` Convention** | JSON Catalog & Agent Packaging | Community standard for auth-free static JSON packs and YAML-frontmatter `SKILL.md` instructions. | Guided our versioned static JSON pack format (`schemaVersion`, `packVersion`, `sha256`, `minAppVersionCode`) so InLove can ship new seasonal packs via Firestore/CDN with zero binary release. |

---

## Section F: Google Gemini Developer API Direct BYOK Technical Verification (Late 2026)

> **Verified Against**: Official Google AI for Developers documentation (`ai.google.dev/gemini-api/docs/models`, `.../deprecations`, `.../structured-output`, REST reference) — **November 2026**.

### F.1 Verified REST Endpoints & Security Rules

| Operation | HTTP Method & Official Endpoint | Auth Header | Token Cost | Purpose in InLove BYOK |
|---|---|---|---|---|
| **Generate Advice / Q&A + Structured JSON** | `POST https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` | `x-goog-api-key: <USER_KEY>` | Standard model billing on user's Google AI Studio project | Direct on-device Gift Concierge & interactive Q&A Idea Saver — bypasses InLove Cloud Functions completely. |
| **Validate API Key & Discover Live Models** | `GET https://generativelanguage.googleapis.com/v1beta/models` | `x-goog-api-key: <USER_KEY>` | **0 tokens** (metadata call) | **"Test Connection"** button in Settings + populates dynamic live model list filtered by `supportedGenerationMethods.contains("generateContent")`. |
| **Verify Single Selected Model** | `GET https://generativelanguage.googleapis.com/v1beta/models/{model}` | `x-goog-api-key: <USER_KEY>` | **0 tokens** (metadata call) | Ultra-lightweight single-model readiness check before saving or calling `generateContent`. |

**Mandatory Security Invariants**:
1. **NEVER** pass `?key=...` in the URL query string — ALWAYS send `x-goog-api-key` in the HTTP request header so proxies, OkHttp/URLSession breadcrumbs, and crash logs never record the user's secret key.
2. **NEVER** log the key, send it to InLove's servers/Firestore, or include it in Android Auto Backup / iCloud Backup (`EncryptedSharedPreferences` / Android Keystore on Android; iOS Keychain with `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` on iOS).
3. **ALWAYS** run `AiPromptBuilder.sanitizeFreeText(...)` before sending profile hints so real names, phone numbers, emails, and private URLs are stripped even on direct BYOK calls.

---

### F.2 CRITICAL Late-2026 Model Lifecycle & Deprecation Matrix (Verified Nov 2026)

> **⚠️ Important Discovery**: Live verification against `ai.google.dev/gemini-api/docs/deprecations` on **November 20, 2026** shows that **`gemini-2.5-flash` and `gemini-2.5-pro` were formally deprecated on November 2, 2026**, restricted to existing projects, and scheduled to **auto-reroute starting December 1, 2026**. New BYOK API keys created in late 2026 should default to the active **Gemini 3.x** stable models or **`gemini-2.5-flash-lite`**!

| Model ID | Status (Nov 2026) | Free Tier on Google AI Studio? | Role in InLove BYOK Model Picker | Notes / Lifecycle Action |
|---|---|---|---|---|
| **`gemini-3.5-flash-lite`** | **Active Stable (Recommended Default — Fast/Lite)** | **Yes** (subject to standard project RPM/RPD limits) | **Recommended Default #1 (Nhanh & Tiết kiệm)** | Ultra-low latency, high throughput, ideal for quick gift/date Q&A & structured JSON idea cards. |
| **`gemini-3.8-flash`** | **Active Stable (Recommended Pro-Grade Flash)** | **Yes** (subject to standard project limits) | **Recommended #2 (Thông minh & Sâu sắc)** | Flagship workhorse Flash model with adjustable thinking (`thinking_level`); best for nuanced multi-day anniversary itineraries & creative love notes. |
| **`gemini-3.1-flash-lite`** | **Active Stable** | **Yes** | Available via dynamic model list | Reliable lightweight Flash-Lite alternative. |
| **`gemini-2.5-flash-lite`** | **Active (Not Deprecated)** | **Yes** (legacy/existing projects; new projects nudged to 3.x) | **Legacy Stable Fallback** | No shutdown date announced on Gemini Developer API; safe fallback if a user's project explicitly uses 2.5-lite. |
| **`gemini-2.5-flash`** | **Deprecated (Nov 2, 2026)** → Auto-routes to `gemini-3.5-flash-lite` on **Dec 1, 2026** | Legacy existing projects only | **Legacy Compat Only** *(do NOT set as default for new keys!)* | If a user manually selects or migrates from `gemini-2.5-flash`, display subtle note pointing to `gemini-3.5-flash-lite` / `gemini-3.8-flash`. |
| **`gemini-2.5-pro`** | **Deprecated (Nov 2, 2026)** → Auto-routes to `gemini-3.8-flash` on **Dec 1, 2026** | Legacy / Paid | **Legacy Compat Only** | Migrate to `gemini-3.8-flash` (or `gemini-4-hydrogen` / `gemini-4-argon` on paid tiers if returned by `GET /v1beta/models`). |

**Zero-Code-Update Future-Proofing Strategy for the Settings Model Picker**:
1. Ship **3 curated presets** in the picker:
   - `gemini-3.5-flash-lite` *(Default — Fast & Free-tier friendly)*
   - `gemini-3.8-flash` *(Smarter — Deep romantic planning)*
   - `gemini-2.5-flash-lite` *(Classic Lightweight Fallback)*
2. When the user taps **"Test Connection"**, call `GET https://generativelanguage.googleapis.com/v1beta/models` (0 tokens) and dynamically populate/refresh the dropdown with any live `gemini-*` models whose `supportedGenerationMethods` includes `"generateContent"` (excluding embedding/vision-only/deprecated models if flagged). Even when Google ships Gemini 4/5 models in 2027+, users can select them immediately with **zero app update**!

---

### F.3 Exact `generateContent` Request & Structured JSON Schema Template

> **REST `responseSchema` Rule Verified**: Inside `generationConfig`, set `responseMimeType: "application/json"` and use **UPPERCASE OpenAPI 3.0 type names** (`"OBJECT"`, `"ARRAY"`, `"STRING"`, `"INTEGER"`, `"BOOLEAN"`). Omitting `responseMimeType` when passing `responseSchema` causes HTTP `400 Invalid Argument`.

```http
POST https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent
Content-Type: application/json
x-goog-api-key: AIza...USER_KEY...
```

```json
{
  "systemInstruction": {
    "parts": [
      {
        "text": "You are InLove Concierge, a warm, culturally aware romantic advisor. Answer the user's question conversationally in 'replyText', and include 1 to 4 ready-to-save structured ideas in 'suggestedItems' matching the exact JSON schema. Strictly honor all allergies, dislikes, budget caps, and cultural taboos. Never include personal names or contact info."
      }
    ]
  },
  "contents": [
    {
      "role": "user",
      "parts": [
        {
          "text": "Gợi ý combo tặng hoa + quà dưới 600k và 1 quán hẹn hò chill cho 20/10 ở Sài Gòn, bạn gái thích gốm và trà sữa."
        }
      ]
    }
  ],
  "generationConfig": {
    "temperature": 0.7,
    "maxOutputTokens": 1400,
    "responseMimeType": "application/json",
    "responseSchema": {
      "type": "OBJECT",
      "required": ["replyText", "suggestedItems"],
      "properties": {
        "replyText": {
          "type": "STRING",
          "description": "Warm conversational reply answering the user's question directly."
        },
        "suggestedItems": {
          "type": "ARRAY",
          "items": {
            "type": "OBJECT",
            "required": ["domain", "title", "whyItWorks", "budgetTier", "priceDisplay", "interestKeys", "loveLanguages", "prepTip"],
            "properties": {
              "domain": {
                "type": "STRING",
                "enum": ["GIFT_COMBO", "COUPLE_ITEM", "DINING_FOOD", "OUTING_TREND", "OCCASION"]
              },
              "title": { "type": "STRING" },
              "whyItWorks": { "type": "STRING" },
              "budgetTier": {
                "type": "STRING",
                "enum": ["TIER_1_BUDGET", "TIER_2_MODERATE", "TIER_3_ELEVATED", "TIER_4_LUXURY"]
              },
              "priceDisplay": { "type": "STRING" },
              "companionOrDishItems": {
                "type": "ARRAY",
                "items": { "type": "STRING" }
              },
              "interestKeys": {
                "type": "ARRAY",
                "items": { "type": "STRING" }
              },
              "loveLanguages": {
                "type": "ARRAY",
                "items": {
                  "type": "STRING",
                  "enum": ["WORDS_OF_AFFIRMATION", "QUALITY_TIME", "RECEIVING_GIFTS", "ACTS_OF_SERVICE", "PHYSICAL_TOUCH"]
                }
              },
              "prepTip": { "type": "STRING" },
              "leadTimeDays": { "type": "INTEGER" }
            }
          }
        }
      }
    }
  }
}
```

### F.4 Client HTTP Status & Resilience Handling Matrix

| HTTP Status | Meaning | User-Facing Friendly Message (ARCH-05 Compliant, Zero Jargon) | Client Action |
|---|---|---|---|
| **`200 OK`** | Request succeeded | Show conversational `replyText` + 1-tap **"Lưu vào dữ liệu của tôi"** cards | Parse `candidates[0].content.parts[0].text` safely; strip markdown fences if ever present. |
| **`400 Bad Request`** | Invalid API key format or unsupported schema/model parameter | *"Mã khóa chưa hợp lệ hoặc model không hỗ trợ. Hãy kiểm tra lại mã khóa từ Google AI Studio."* | Offer fallback retry without `responseSchema` (prompt-enforced JSON) if schema rejected by a custom model. |
| **`401` / `403`** | Key revoked, restricted, or region-blocked | *"Mã khóa không có quyền truy cập Gemini. Hãy kiểm tra cài đặt khóa tại Google AI Studio."* | Do NOT delete user's typed key automatically; let them edit/retest. |
| **`404 Not Found`** | Model ID deprecated/removed or typo | *"Model này hiện không còn khả dụng. Hãy bấm Kiểm tra kết nối để chọn model mới nhất."* | Trigger `GET /v1beta/models` refresh to suggest active models (`gemini-3.5-flash-lite` / `gemini-3.8-flash`). |
| **`429 Too Many Requests`** | Free-tier RPM/RPD rate limit hit | *"Bạn đang chạm giới hạn lượt gọi miễn phí của Google AI Studio. Thử lại sau ít phút hoặc chuyển sang model Flash-Lite nhé."* | Respect `Retry-After` if present; never spin in a retry loop; suggest `gemini-3.5-flash-lite`. |
| **`500` / `503` / Timeout** | Transient Google outage or offline device | *"Không kết nối được tới Google Gemini lúc này. InLove vẫn giữ gợi ý ngoại tuyến sẵn sàng cho bạn."* | Graceful fallback to `SmartRuleGiftAdvisor` + local catalog. |
