# «Raqamli inventar» mobil ilovasi — foydalanuvchi qo'llanmasi (Android)

Versiya 0.1 · 05.11.2026 · TZ §13 «Foydalanuvchi qo'llanmalari — har bir rol uchun alohida»

> Bu qo'llanma Android ilovasi uchun. iOS ilovasi xuddi shu ekranlarga ega (iOS ishlab chiquvchisi o'z skrinshotlarini qo'shadi).

## 1. Boshlash

1. Ilovani o'rnating (Google Play yoki universitet MDM orqali). Android 10 va undan yangi telefon kerak.
2. Ilovani oching, **login** va **parol**ni kiriting. Rahbariyat, buxgalteriya va administratorlar SMS-kodni ham kiritadi (ikki bosqichli kirish).
3. Telefon tizimda ro'yxatdan o'tadi. Agar telefon yo'qolsa, administrator uni bloklaydi va undagi barcha ma'lumotlar o'chadi.
4. Ilova bir muddat ishlatilmasa, o'zi chiqib ketadi (muddatni server belgilaydi). Qayta kiring.
5. Tilni **Profil → Til** bo'limida o'zgartiring: o'zbekcha, ruscha yoki inglizcha.

### Pastki menyu

| Tugma | Nima uchun |
|---|---|
| **Asosiy** | Rolingizga mos tezkor amallar (berish, ko'chirish, markirovka…) |
| **Skaner** | Har qanday QR-ni skanerlab, buyum kartochkasini ochish |
| **Mulkim** | Sizga biriktirilgan buyumlar (komissiya a'zolarida bu yerda **Sanoq**) |
| **Vazifalar** | Tasdiqlashingiz kerak bo'lgan hamma narsa bitta ro'yxatda |
| **Profil** | Ism, rol, til, chiqish |

Xavfsizlik xodimida «Skaner» o'rnida **Darvoza** bo'ladi.

## 2. Skanerlash (hamma uchun)

- **Kamera**: QR-ni ramka ichiga keltiring. Qorong'ida chiroq tugmasini bosing.
- **Qo'l skaneri** (Bluetooth yoki terminal): skaner tugmasini bosing — ilova o'zi qabul qiladi.
- **Raqam bo'yicha**: yorliq o'qilmasa, inventar yoki seriya raqamini yozing.
- Har skanerda ovoz va tebranish bo'ladi: **qisqa signal** — qabul qilindi, **ikki marta** — takroriy, **uzun** — xato.
- Faqat TTPU yorliqlari qabul qilinadi. Boshqa QR-kod qizil xabar bilan rad etiladi.

## 3. Moddiy javobgar shaxs (MJSh) va bo'lim boshlig'i

### 3.1. Mening mulkim
**Mulkim** bo'limida sizga biriktirilgan barcha buyumlar va ularning holati ko'rinadi. Holat tugmachalari bilan saralang yoki nomi/raqami/xona bo'yicha qidiring. Buyumni bosing — kartochkasi ochiladi.

Tepada sariq lavha chiqsa («N ta buyum tasdig'ingizni kutmoqda»), uni bosing — **Vazifalar**ga o'tasiz.

### 3.2. Buyumni qabul qilish
1. **Vazifalar**da buyumni bosing.
2. **Tasdiqlash** → telefoningizga kelgan **6 xonali kodni** kiriting → **Tasdiqlash**.
   Telefoningizda E-IMZO o'rnatilgan bo'lsa, **E-IMZO bilan imzolash** ham mumkin.
3. Buyum noto'g'ri bo'lsa: **Rad etish** → sababini yozing (kamida 5 belgi). Buyum omborga qaytadi.

Tasdiqlamaguningizcha javobgarlik omborda qoladi.

### 3.3. Tasdiqlash so'rovlari
**Vazifalar** tepasida boshqa so'rovlar turadi: bo'limlararo ko'chirish, olib chiqish ruxsatnomasi, ta'mirdan qaytgan buyum va boshqalar. **Tasdiqlash** — bir bosish. **Rad etish** — sabab yozing.

### 3.4. Ko'chirish
**Asosiy → Ko'chirish**: buyumni skanerlang → yangi xonani skanerlang → yangi MJShni qidirib tanlang → (ixtiyoriy sabab) → **Ko'chirishni yuborish**. Yangi MJSh tasdiqlaguncha javobgarlik sizda qoladi.

### 3.5. Nosozlik haqida xabar
Buyumni skanerlang → kartochkada **Nosozlik haqida xabar berish** → nima ishlamayotganini yozing → shoshilinchlikni tanlang → (rasm) → **Yuborish**. Buyum kafolatda bo'lsa, ilova yetkazib beruvchining telefonini ko'rsatadi.

### 3.6. Hisobdan chiqarishga ariza
Kartochkada **Hisobdan chiqarishga ariza** → asosni tanlang (yaroqsiz, eskirgan, yo'qolgan, o'g'irlangan, favqulodda) → tavsif yozing → 1–3 ta rasm (yo'qolgan/o'g'irlanganda rasm shart emas) → **Yuborish**. Keyin texnik ekspertiza, komissiya va rektor ko'radi.

## 4. Inventarizatsiya komissiyasi a'zosi

### 4.1. Chiqishdan oldin (internet bor joyda)
**Sanoq** → sessiyani bosing → ro'yxat yuklab olinadi («Yuklab olingan»). Endi **internetsiz ishlaydi**: yerto'la, ombor, qalin devorli xonalar.

### 4.2. Xonada
1. Eshik yonidagi **xona QR-ini** skanerlang → xonaning kutilayotgan ro'yxati ochiladi.
2. Buyumlarni ketma-ket skanerlang:
   - **Yashil ✓** — buyum shu xonada bo'lishi kerak edi.
   - **Sariq** — boshqa xonaga tegishli yoki ro'yxatda yo'q. Pastda alohida ro'yxatda turadi.
   - «Allaqachon sanalgan» — takroriy skaner, ikki marta sanalmaydi.
3. Buyum holati sukut bo'yicha **soz**. O'zgartirish uchun qatorni bosing: holat (soz / ta'mirtalab / yaroqsiz), izoh, rasm → **Saqlash**.
4. Yorliq shikastlangan bo'lsa: raqamini **qidiruv maydoniga** yozing va tanlang. Portativ printer bo'lsa — qatorni bosing → **Yorliqni qayta chop etish** → sabab → **Chop etish** (raqam o'zgarmaydi).
5. Tugatgach **Xonani yakunlash**. Ilova nechta buyum topilmaganini ko'rsatadi; ular komissiya hisobotiga tushadi.

### 4.3. Yuborish
Tepada «N ta yozuv yuborilishi kutilmoqda» turadi. Internet paydo bo'lishi bilan ilova o'zi yuboradi (ilova yopiq bo'lsa ham, 15 daqiqada bir). Tezroq kerak bo'lsa **Yuborish**ni bosing.
- Qizil qator «Server qabul qilmadi» — sababini o'qing: **Qayta urinish** yoki **O'chirish**.
- «Boshqa a'zonikidan farq qiladi» — bu xato emas: **rais** hal qiladi.

### 4.4. Komissiya raisi
Sessiya ichida **Ziddiyatlar** tugmasi bor. Har bir buyum uchun a'zolar yozgan variantlar ko'rinadi — to'g'risini bosing.

## 5. Ombor mudiri
**Asosiy** bo'limida: **Yorliqni tekshirish** (yopishtirilgan yorliqni skanerlash), **Boshlang'ich markirovka** (xona bo'yicha), **Bo'limga berish** (buyum → xona → qabul qiluvchi → xizmat xati raqami yoki istisno izohi → **Berish**).

## 6. Xavfsizlik xizmati
**Darvoza**: chiqayotgan buyumning QR-ini skanerlang.
- **Yashil «RUXSAT BOR»** va «… gacha amal qiladi» — o'tkazing.
- **Qizil «RUXSAT YO'Q»** va sabab (ruxsatnoma yo'q / muddati o'tgan / hisobdan chiqarilgan) — to'xtating.
- «Tekshirib bo'lmadi» — internet yo'q: qog'ozdagi ruxsatnomani tekshiring.

Javob 10 soniya turadi yoki keyingi skanergacha.

## 7. Xabarnomalar
Ilova quyidagilar haqida xabar beradi: sizga buyum berildi, tasdiq kerak, sessiya ochildi, buyum «Qidiruvda», qaytish muddati o'tdi va boshqalar. Xabarni bossangiz, kerakli ekran ochiladi. «Qidiruvda» va muddati o'tgan qaytish haqidagi xabarlarni o'chirib bo'lmaydi.

## 8. Muammolar

| Belgi | Nima qilish kerak |
|---|---|
| Kamera ochilmaydi | Telefon sozlamalarida ilovaga kamera ruxsatini bering |
| «Internet yo'q» | Sanoq internetsiz ishlaydi; boshqa amallar uchun Wi-Fi ga ulaning |
| «Sessiya tugadi» | Qayta kiring |
| Printer ro'yxatda yo'q | Printerni telefonning Bluetooth sozlamalarida ulang, Bluetooth ruxsatini bering |
| Telefon yo'qoldi | Darhol administratorga xabar bering: telefon bloklanadi va ma'lumotlar o'chadi |
