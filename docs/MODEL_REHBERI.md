# 3B şampiyon modeli, silah ve animasyon rehberi

Bir şampiyona 3B görünüş eklemenin tarifi. Plan, kadro ve üretim partileri: [arge/11_3b_model_plani.md](arge/11_3b_model_plani.md).
Altyapı `src/client/java/com/kuzencraft/sampiyonlar/client/model/` altında; bu belge onu **kullanmayı** anlatır. Kalite çıtası
üç pilottur (kullanıcı onayladı): `doymaz_canavar` (tam model), `zehirli_izci` (minik), `kral_muhafizi` (insan + kılıç). 1. üretim
turunun (Y1, M1, İ1: 10 şampiyon) ortaklaşan parçaları, klipleri ve boyayıcıları kitaplıkta; örnek olarak en yakın modeli seç
(aşağıdaki tablolarda her parçanın yanında hangi şampiyondan geldiği yazılı).

## Özet: bir şampiyon = üç dosya, ortak dosya yok

| Ne | Nerede |
|---|---|
| Model, silah ve klip bağlamaları | `client/model/sampiyon/<Ad>Modeli.java` (`@ModelSahibi(<Şampiyon>.class)`, `ModelTanimi`'dan türer) |
| Doku ve silah üretimi | `araclar/model/<id>.py` → `uret()` (kitaplık: `_ortak.py`, `_doku.py`, `_minik.py`) |
| Skin (insan) | `araclar/skin/<id>.py` → `skin()` (ortak yüz: `araclar/skin/_insan.py`); `skinler.py`'deki eski fonksiyonu ve sözlük satırını sil |
| Kendi klibinin süresi (varsa) | `src/main/veri/lol/sampiyonlar/<id>.json` → `"mcKlipSuresi": {"<klip>": saniye}` |
| Biçim değiştiren yetenek (varsa) | şampiyon sınıfında `BAYRAK_<AD>` + `ModelBayraklari.ayarla(...)`, model dosyasında `k.gizle("parca", BAYRAK_<AD>)` (aşağıda "Görünüş bayrağı") |

Kayıt listesi yoktur: `Modeller` paketi, `modeller.py` klasörü tarar. İki oturum iki ayrı şampiyon eklediğinde hiçbir dosyada
çakışmaz. Ortak kitaplığa (aşağıda) **üretim oturumu eklemez**: eksik parça / klip önce şampiyon dosyasında yazılır, bitiş notunda
"ortaklaşmaya aday" diye bildirilir; ortaklaştırmayı yönetim yapar (plan → "Paralel partilerin kuralları").

Her değişiklikten sonra:
```
python araclar/modeller.py <id>                 dokuyu / silahı yeniden üret (+ skin: python araclar/skinler.py)
python araclar/model_onizleme.py <id>           ModelTest'i koşar, build/model-onizleme/<id>.png kontak sayfasını üretir (~1,5 dk)
python araclar/model_onizleme.py --kitaplik <id>    + ortak kitaplığın klipleri ve (insanda) hazır taşıma pozları
python araclar/model_onizleme.py --yalniz-birlestir <id>    testi koşmadan eldeki görüntülerden
python araclar/model_onizleme.py <id> --cikti <not klasörü> --onek parti-   sayfayı not klasörüne <onek><id>.png diye kopyala
python araclar/poz_sim.py pozlar | ciz | olc    taşıma pozu / klip açısını oyunsuz dene (omuzluk-kafa-silah çarpışması)
gradlew runClientGameTest -Ptest=ModelAltyapiTest   doku denetimi dahil (DokuDenetimi: çakışan / boyanmamış / taşan yüz)
```
Kontak sayfasına **kendin bak** (aşağıda "Sayfada neye bakılır"), sonra paylaşılan not klasörüne kopyala.

## En kısa yol (tür başına)

### İnsan (35 şampiyon) — beklenen 2-3 önizleme turu, ~30-40 dk

1. Skin `araclar/skin/<id>.py`: `temel(...)` + `insan_yuzu(s, ten, ten_k, sac, ifade=..., agiz=..., sakal=...)`; dış katmanı 3B
   parçaların örteceği yerlerde boşalt. Eski skin `skinler.py`'deyse fonksiyonu sil, sözlükten çıkar (Kral Muhafızı örneği).
2. Model `KralMuhafiziModeli` kopyası: `InsanParcalari` kurucularıyla ek parçalar (miğfer, tüy, göğüs, kemer, peştamal, pelerin,
   omuzluk (yuvarlak / kürk), kol / bacak zırhı, diken, hayvan başlığı, sırt sancağı) + `k.ek(tanim(), InsanParcalari::herKare)`.
   Zırhlı ağır silahlı: `KanliBaltaModeli`; kürklü: `OlmezSavasciModeli`; mızrak: `HilalMizrakModeli`; sırt parçası ve biçim
   bayrağı: `SancakPrensiModeli`.
3. Silah `_ortak.silah(...)` (dik modelle, `TUTUS_DIK`), `k.silah("<id>")`, taşıma `k.insanPozu(TasimaPozu.<HAZIR>)`.
4. Klipler önce kitaplıktan (aşağıdaki tablo; mızrak / sopa / asa için `MIZRAK_*`, tam tur savurma `DONEREK_SUPURME`); geri
   çağırma `Klipler.DIZ_COKME` (varsayılan). Şampiyona özgü hareket kendi klibi.
5. Doku `araclar/model/kral_muhafizi.py` kopyası: `PARCALAR = {**migfer_yerleri(u, v), ...}` + `metal_boya` / `kumas_boya` /
   `yuz_boya` (+ `kurk_boya`, `sac_boya`, `diken_boya`). Java'daki (u, v) ile `*_yerleri(u, v)` aynı olmalı.

### Minik (7 şampiyon) — beklenen 3-4 tur, ~1 saat

1. Model `ZehirliIzciModeli` kopyası (ağır silahlı: `KucukCekicModeli`, atıcı: `FitilCiniModeli`, top: `MinikTopcuModeli`):
   `MinikIskelet.govde()` + kendi parçaların (şapka, kulak...), saç `MinikIskelet.sacKabugu`, örgü `MinikIskelet.orgu`, elde
   tutulan `MinikIskelet.elde(kok, "silah", ...)` (+ birinci şahıs kolu: `birinciSahisKoluAgi()` + `elde` + `katman`), göz
   kapakları `MinikIskelet.kapaklar(kafa, u, v)`, küre / kalkan / kıvılcım `NesneParcalari`.
2. Duruş salınımı, göz kırpma, "elde tutan kol az sallanır" `MinikModel`'de hazır; kapalı göz için `gozlerKapali(s)`'i ez;
   sarkan örgü / kuyruk `sarkit(zincir, ebeveyn, s, faz, yan)`; klipte elde beliren nesne (sırttan kalkan, kemerden bomba)
   kurucuda `eldeGoster(ad, klip, bas, son)[.sirttan(parca)][.anaElde()]`; kulak seğirmesi `seyrek(t * 0.05F)`.
3. Doku `zehirli_izci.py` kopyası: `Tuval()`, `minik_govde(...)`, `minik_yuz(t, ten, ifade=...)`, `goz_kapagi_dokusu(t, u, v, ten)`,
   malzemeler `kurk/kumas/deri/duz`, birkaç kutuya yayılan desen için `kutu3b`, düzlem tüy `tuy_duzlemi`; 1. turdan
   `sac_kabugu`, `sac_rengi`, `orgu_boya`, `kure_boya`, `yuvarlak_kalkan_boya`, `kivilcim_boya`, `Tuval.cerceve`.
4. Klipler: nişan alan minik `Klipler.YUZE_GETIRME` (silah → ana eldeki `sag_silah`), ağır silah `MINIK_AGIR_INDIRME` /
   `MINIK_AGIR_CAPRAZ`, büyücü `BUYU_FIRLATMA`, `KANAL`; kendine özgü olanlar `Klip.ozel` (konum ofsetleri
   `x / MinikIskelet.KONUM_OLCEGI`; elde tutulanın açısı φ hesabıyla, "Tuzaklar").

### Yaratık (6 şampiyon) — beklenen 3 tur biçim + 1 ton turu, ~1,5-2 saat

1. Model `DoymazCanavarModeli` kopyası (kürklü: `FirtinaAyisiModeli`, `KurtAvciModeli`; basık / göbekli: `NehirOburuModeli`);
   kemik adları ortak yaratık adları (aşağıda) olsun ki `PENCE` / `SOL_PENCE`, `ISIRIK`, `KUKREME`, `COKME` / `OTURMA`
   kitaplıktan bağlansın. Diken / yüzgeç `YaratikParcalari.diken / katli`, kürk tutamı `YaratikParcalari.tutam`.
2. Doku `doymaz_canavar.py` kopyası (kürk: `firtina_ayisi.py`): elle seçilmiş ya da `merdiven_kur(renk)` ton merdivenleri,
   `boya_kutu(img, YER[ad], ramp, deri_boyayici(...) | kurk_boyayici(...))`, `karin_plakasi`, `kemik_boyayici` +
   `kok_karistir`, `damar`, `yara`, `dis_duzlemi`, `sirt_cizgisi`, `cizgi` (şimşek / savaş boyası), `deri_serit`.
3. Yürüme döngüsü kendi klibin (bacak zinciri her yaratıkta farklı), `yuru(YURUME, s, hız, güç)`.

## Üç model türü

Model dosyasının `kur(ModelKurucu k)` yöntemi türü seçer (en çok biri):

### 1. İnsan: oyuncu modeli + ek parça + silah

Oyuncu modeli ve skin aynen kalır; üstüne parça takılır, ele silah verilir, klipler oyuncu kemiklerini oynatır.
Örnekler: `KralMuhafiziModeli` (bitmiş örnek: hepsi ortak kitaplıktan), `DemirBoynuzModeli` (yalnız ek parça).

```java
@ModelSahibi(KralMuhafizi.class)
public final class KralMuhafiziModeli extends ModelTanimi {
	@Override
	public void kur(ModelKurucu m) {
		m.ek(tanim(), InsanParcalari::herKare);                // tüy, pelerin, peştamal, omuzluk canlanır
		m.insanPozu(TasimaPozu.MUHAFIZ);                       // sürekli taşıma pozu
		m.silah("kral_muhafizi");
		m.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_TERS, Klipler.AGIR_DIKEY);
		m.geriCagirma(Klipler.DIZ_COKME);
	}

	private static LayerDefinition tanim() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition kok = mesh.getRoot();
		PartDefinition kafa = kok.addOrReplaceChild("kafa", migfer(CubeListBuilder.create(), 0, 0), PartPose.ZERO);
		tuy(kafa, 60, 0, 40, 6, -10.5F);
		PartDefinition govde = kok.addOrReplaceChild("govde", kemer(gogusPlakasi(CubeListBuilder.create(), 0, 24, true), 0, 32, true), PartPose.ZERO);
		pestamal(govde, 36, 32);
		pelerin(govde, 0, 40);
		for (boolean sol : new boolean[] {false, true}) {
			PartDefinition kol = kok.addOrReplaceChild(sol ? "sol_kol" : "sag_kol", kolZirhi(CubeListBuilder.create(), sol, 80, 26), PartPose.ZERO);
			omuzluk(kol, sol, 80, 0);
			kok.addOrReplaceChild(sol ? "sol_bacak" : "sag_bacak", bacakZirhi(CubeListBuilder.create(), sol, 80, 34), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 128, 64);
	}
}
```
- `tanim()` kökünde oyuncu kemiklerinin adını taşıyan parçalar olur: `kafa`, `govde`, `sag_kol`, `sol_kol`, `sag_bacak`,
  `sol_bacak` (gerekenler). Kemik kökü `PartPose.ZERO`, kutular oyuncu modelinin piksel ölçeğinde: kafa (−4..4, −8..0, −4..4),
  gövde (−4..4, 0..12, −2..2), sağ kol kemiğine göre (−3..1, −2..10, −2..2), sol kol (−1..3, …), bacak (−2..2, 0..12, −2..2).
  y aşağı artar, model −Z'ye bakar, **sağ = −x**.
- **Hazır ek parçalar (`InsanParcalari`)**: her kurucu dokudaki yerini tek bir (u, v)'den alır; blok boyu javadoc'ta. Betikte aynı
  yerleşim `_doku.py → migfer_yerleri, tuy_yerleri, gogus_yerleri, kemer_yerleri, pestamal_yerleri, pelerin_yerleri,
  omuzluk_yerleri (yuvarlak=True), kurk_omuzluk_yerleri, hayvan_basligi_yerleri, sancak_yerleri, kol_zirhi_yerleri,
  bacak_zirhi_yerleri`. Her tür için eşya / nesne parçaları ayrıca `NesneParcalari`'nda (küre, yuvarlak kalkan, kıvılcım).

  | Kurucu | Parça (doku bloğu) | Canlanma (`herKare`) |
  |---|---|---|
  | `migfer(b, u, v)` | bant + kubbe + tepe (60x23) | — |
  | `tuy(kafa, u, v[, ucU, ucV, y])` | iki parçalı tüy `tuy` / `uc` (12x18) | yürüyüşle savrulur, nefesle esner |
  | `gogusPlakasi(b, u, v, amblem)` | plaka + amblem (28x8) | — |
  | `kemer(b, u, v, toka)` | kemer + toka (36x7) | — |
  | `pestamal(govde, u, v[, en, boy])` | önde `etek` (10x9) | öne çıkan bacakla açılır |
  | `pelerin(govde, u, v[, en, boy])` | sırtta `pelerin` (22x15) | yürürken arkaya açılır, arkaya giden bacağa girmez |
  | `omuzluk(kol, sol, u, v[, lam, kanat])` | kubbe + 2 lam + kanat (40x26) | kolun dönüşünün `OMUZ_KARSI`=0,5'ini geri alır |
  | `omuzluk(kol, sol, u, v, lam, false, true)` | iri yuvarlak: + artı biçimli iki kat `kat` (56x26; kanatsız; Sancak Prensi) | aynı |
  | `kurkOmuzluk(kol, sol, u, v)` | kürk yığını, adı `omuzluk` (60x12; Ölmez Savaşçı) | aynı |
  | `diken(ebeveyn, ad, sol, Diken, x, y, z, xRot, zRot)` | iki parçalı diken `ad` + `ad_uc`, sol ayna (tür `YaratikParcalari.Diken`; Kanlı Balta) | — |
  | `hayvanBasligi(b, u, v)` | giyilmiş hayvan kafası: kafa + burun + uç + iki kulak + ense postu (84x13; Ölmez Savaşçı) | — |
  | `sirtSancagi(govde, u, v, duruş)` | sırtta direk + topuz + kol + menteşeli `bayrak` (20x27; Sancak Prensi) | bayrak dalgalanır, yürürken arkaya savrulur |
  | `kolZirhi(b, sol, u, v)` | dirseklik + bileklik (40x7) | — |
  | `bacakZirhi(b, sol, u, v)` | uyluk plakası + dizlik (18x15) | — |
  | `ayna(b, sol, u, v, x, y, z, w, h, d)` | kendi parçan: sağ koordinatla yaz, sol ayna kendiliğinden | — |
- `herKare(ModelPart kok, AvatarRenderState s)`: kendi sallanan parçan varsa önce `InsanParcalari.herKare(kok, s)` çağır, sonra
  kendininkini. Yalnız kendi alt parçalarına dokun; oyuncuya özel bilgi yalnız `s`'ten.
- **Taşıma pozu (`TasimaPozu`, `k.insanPozu(...)`)**: `MUHAFIZ` (büyük kılıç omuzluğun önünde dik; Kral, Ölmez), `ONDE_DIK`
  (asa / sancak önde dik; Sancak Prensi), `YAN_TEK_EL` (hafif silah yanda, uç öne-aşağı; henüz kullanan yok), `IKI_EL` (balta /
  büyük silah önde çapraz, öbür el sapta; Kanlı Balta), `ASA` (yürüme sopası gibi yanda; Hilal Mızrak'ın mızrağı). `ONDE_DIK`
  uzun sapı (mızrak) yüzün tam önüne koyar: mızrakta `ASA`. `YAN_TEK_EL` 2. turda (İ2) ilk kez kullanılacak: ilk kullanan cilalar (gerekirse `new TasimaPozu("ad", kolX, kolY, kolZ, silahX, silahY,
  silahZ, destek)` ile kendi değerin). Klip oynarken poz klibin başında / sonunda yumuşakça vanilya eşya tutma pozuna
  (sağ kol −18°, bütün kliplerin tabanı) geçer (`TasimaPozu.klipAgirligi`).
- Gövde çok değişecekse (kafa değişimi, dört bacak) insan türü yetmez: tam modele al.

### 2. Tam model: yaratıklar

Oyuncu modeli (ve zırhı) gizlenir, yerine kendi modelin çizilir. Vuruş kutusu, gölge, can çubuğu, görünmezlik oyuncununki.
Örnek: `DoymazCanavarModeli`.

```java
k.tam(tanim(), Govde::new).boy(2.25F).birinciSahisKolu(birinciSahisKolu());
k.duzVurus(Klipler.PENCE);
k.geriCagirma(Klipler.COKME);
```
- `Govde extends VarlikModeli`: `poz(s)` içinde sürekli hareketi yaz (kafa bakışı `s.yRot / s.xRot`, nefes `s.ageInTicks`,
  yürüme döngüsü `yuru(YURUME, s, hız, güç)`). Tetiklenen klip tabanda üstüne uygulanır; modelde oyuncuya özel alan tutma.
- Model vanilya yaratıkları gibi durur: **ayaklar y = 24**, öne −Z.
- **Ortak yaratık kemik adları** (kitaplığın yaratık klipleri bunları oynatır, eksik olan atlanır): `kalca` → `karin` → `gogus`
  zinciri, `gogus` altında `kafa` (+ `cene`), `sag_kol` / `sol_kol` → `sag_on_kol` → `sag_el`, `sag_bacak` → `sag_baldir` →
  `sag_ayak`, `kalca` altında `kuyruk1` → `kuyruk2` → `kuyruk3`, `kok` bütün model.
- **Diken / yüzgeç (`YaratikParcalari`)**: `diken(ebeveyn, ad, Diken, x, y, z, xRot, zRot)` (taban + `ad_uc`), `katli(ebeveyn, ad,
  Kat[], x, y, z, xRot)` (yüzgeç-diken katları). Eğik zincire takarken açıyı `goreliAci(dünya açısı, ebeveyn eğimleri...)`
  ile hesapla.
- `boy(blok)`: görünen modelin tepesi (can çubuğu ve etiket oraya oturur). Büyüme (`Attributes.SCALE`) kendiliğinden yansır.
- `birinciSahisKolu(LayerDefinition)`: kökte `sag_kol` ve `sol_kol`, omuz (∓5, 2, 0), kutu aşağı ~10 piksel. Verilmezse birinci
  şahısta el çizilmez. Pençe uçları kol doğrultusunda olsun (yana yatıkken elin arkasında kalıyordu); HUD'un yanında görünsün
  diye oyuncu kolundan 2 piksel dışarıda.

### 3. Minik: ortak kısa iskelet

Sekiz minik şampiyon `MinikIskelet`'i paylaşır (iri kafa, kısa gövde / kol / bacak, ~1,2 blok). Yürüme, bakış, nefes, duruş
salınımı, göz kırpma, elde tutan kolun az sallanması ve birinci şahıs kolu hazır gelir. Örnek: `ZehirliIzciModeli`.

```java
MeshDefinition ag = MinikIskelet.govde();
PartDefinition kafa = ag.getRoot().getChild("kafa");
kafa.addOrReplaceChild("sapka", CubeListBuilder.create().texOffs(64, 0).addBox(...), PartPose.ZERO);
MinikIskelet.kapaklar(kafa, 72, 37);                               // göz kapakları (kırpma)
MinikIskelet.elde(ag.getRoot(), "silah", Sinif::boru, PartPose.offsetAndRotation(MinikIskelet.EL_X, MinikIskelet.EL_Y, 0, 0.42F, 0, 0));
k.minik(ag, Govde::new).boy(1.4F).birinciSahisKolu(birinciSahisKolu());
```
- Kemikler oyuncu modelindeki gibi **düz** dizilir (hepsi kökün çocuğu): ortak klip kitaplığı hiç değişmeden çalışır.
- Doku 128x64 model pikseli (`_minik.Tuval`: 2 kat çözünürlük, 256x128 resim): **sol üst çeyrek (x < 64, y < 32) ortak gövde**
  (`minik_govde` boyar), **geri kalanı senin parçaların**. Yerleşim tablosu `MinikIskelet` javadoc'unda.
- Elde tutulan (boru, asa, çekiç, top) **modelin parçasıdır**: `MinikIskelet.elde(kok, "silah", ...)` iki kola `sag_silah` /
  `sol_silah` takar, yalnız ana eldeki görünür (yarı saydamken de modelle birlikte saydam). `k.silah(...)` minikte kullanma.
  Kendi klibinde `sag_silah` yaz (sol elli oyuncuda ayna `sol_silah`'ı oynatır); ortak kliplerdeki `silah` kemiği minikte
  kendiliğinden ana eldeki `sag_silah` / `sol_silah`'a gider.
- Şampiyona özel sürekli hareket: `MinikModel`'den türet, `minikPoz(s)` yaz, gerekirse `gozlerKapali(s)`; `k.minik(ag, Sinif::new)`.

## Doku kitaplığı (`araclar/model/`)

| Dosya | İçerik |
|---|---|
| `_ortak.py` | küp açılımı `kutu / yuz / boya / nokta`, renk `golge` (düz çarpma), `ton(renk, k)` (ton kaydırmalı: gölge mora, ışık sarıya), `karistir`, `gur` (konuma bağlı gürültü), `hex_`, `merdiven_kur(renk, n)` (tek renkten ton merdiveni), `silah`, `TUTUS_DIK`, `kaydet` |
| `_doku.py` | 1 piksel = 1 texel: `merdiven` (2x2 Bayer titreşimi, genlik 0,7), `boya_kutu(img, yer, ramp, fn)`, `isik`, `kenar_golgesi`; yaratık: `deri_boyayici` (pul + eklem + parlaklık), `pul_deseni`, `kurk_boyayici` (kayık sıralı V tutam; `tutam=(en, boy)`, uzun tüy (1, 4), kısa (1, 2); Fırtına Ayısı), `karin_plakasi`, `kemik_boyayici` (kökten uca açılır), `kok_karistir`, `damar`, `yara`, `dis_duzlemi`, `sirt_cizgisi`; çizgi `cizgi(img, x0, y0, w, h, noktalar, ramp, kalin, parilti)` (`parilti=True` şimşek / büyü izi: düz açık çekirdek + hafif parıltı; değilse fırça izi: savaş boyası, kan), `deri_serit` (sargı / kayış, dikiş; `DERI_MERDIVENI`); insan: `metal_boya` (ışık-gölge, parlama şeridi, perçin, altın kenar, ince lamda yumuşak kenar), `kumas_boya` (kıvrım, kenar şeridi), `kurk_boya` (tutam şeritleri, açık uç, yırtık kenar; Ölmez Savaşçı), `sac_boya` (at kılı, sakal, püskül; Hilal Mızrak), `diken_boya` (kökten uca parlayan çelik diken; Kanlı Balta), `yuz_boya`, `metal_kutu` (silah parçası), `*_yerleri` (InsanParcalari / sancak yerleşimleri) |
| `_minik.py` | `Tuval` (2 kat; `olcek=1` ile 1x doku da), malzemeler `kurk / kumas / deri / duz`, `kutu3b` (birkaç kutuya yayılan 3B benek / şerit), `dikis`, `cerceve` (üstü / altı açık halkanın yüzü), `ayna_kopyala`, `minik_govde`, `minik_yuz(t, ten, ifade=sinsi\|neseli\|kizgin\|uzgun\|saskin\|uykulu, agiz=...)`, `goz_kapagi_dokusu`, `tuy_duzlemi`; 1. turdan: `sac_rengi`, `sac_kabugu` (kakül, ayrık, kırık uç; Küçük Çekiç), `orgu_boya` (balıksırtı, kurdele, püskül), `kure_boya` (artı biçimli kutulara yayılan küre gölgesi, kuşak, perçin, dev=tehlike şeridi; Fitil Cini), `yuvarlak_kalkan_boya` (kenar çemberi, iç halka, perçin, göbek), `kivilcim_boya` |
| `araclar/skin/_insan.py` | `insan_yuzu(s, ten, ten_k, sac, ifade=duz\|kizgin\|uzgun\|kararli, agiz=duz\|genis\|somurtma\|ince, sakal=, kas_satiri=)` |

- Kutu yeri her yerde Java'daki `texOffs` + `addBox` ölçüsüyle aynı demet: `(u, v, w, h, d)`. Şampiyon betiği bunları tek
  tabloda tutar (`YER` / `PARCALAR`). Uyumsuzluğu `ModelAltyapiTest` yakalar (`DokuDenetimi`: farklı kutuların yüzleri dokuda
  üst üste biniyor, yüzün dikdörtgeni boş, yüz dokudan taşıyor; satırlarda doku pikseli koordinatı).
- Düz tek renk yüzey bırakma: ton merdiveni / `ton()`, yüz ışığı, kenar, desen, küçük ayrıntı. Riot görseli kopyalanmaz.
- Betik kesirli boyutu `_ortak.kutu` ile boyayamaz (minikte `Tuval` yarım pikseli boyar); 1x dokuda bir büyüğünü boya.

## Elde silah

Silah **yalnız görüntüdür**: envantere eşya verilmez, sunucu bilmez. İstemci boş ele, `ITEM_MODEL` bileşeni bizim modele bakan
bir yığın koyar; vanilya el katmanı onu el kemiğine bağlı çizer. Vanilya savurma ve klipler silahı taşır.

```python
def uret():
    doku = yeni(64, 64)
    kutular = [(6.5, 5, 7.5, 3, 20, 1, 0, 0), ...]     # (x, y, z, w, h, d, u, v): eşya uzayı 0..16 (−16..32 taşabilir), y yukarı
    metal_kutu(doku, (0, 0, 3, 20, 1), celik, random.Random(1))
    silah("kral_muhafizi", kutular, doku, tutus=TUTUS)  # items/silah + models/item/silah + textures/item/silah
```
- **Dik modelle:** kabza altta, uç +Y, eksen x = z = 8. Böyle modellenen silah `TUTUS_DIK`'i kullanır. Kabzanın ortası ele
  gelsin: thirdperson translation y ≈ tutuş noktası (eşya y) + 5,5 (Kral'ın kılıcında 7).
- Model dosyasında `k.silah("<ad>")`; öbür el için `k.yanSilah("<ad>")`. Silah adı şampiyon kimliğiyle başlasın.
- Görünmez (bakana gizli) oyuncuda silah çizilmez. Tam / minik modelde `k.silah` yalnız birinci şahısta görünür.

## Görünüş bayrağı (biçim değiştiren yetenek)

Yeteneğin bir parçayı göstermesi / gizlemesi (sancak yere dikili → sırttaki gizli; kalkan fırlatıldı → sırttaki gizli; ikinci
biçimde beliren zırh) sunucuda **küçük bir bit**, istemcide **bildirimsel bir satır**dır; şampiyon sınıfına attachment yazılmaz.

```java
// sunucu, şampiyon sınıfı: bit anlamı şampiyonun (0-30); tick'te ya da olayda, yalnız değişince ağa yazar
public static final int BAYRAK_KALKAN = 0;
ModelBayraklari.ayarla(oyuncu, BAYRAK_KALKAN, v.kalkanYer != null);
// istemci, model dosyası
k.gizle("kalkan", KucukCekic.BAYRAK_KALKAN);         // bayrak açıkken parça (ve çocukları) gizli
k.goster("ikinci_bicim", Sinif.BAYRAK_BICIM);         // bayrak açıkken görünür, değilse gizli
```
- `champion/ModelBayraklari`: oyuncu başına tek bit alanı, herkese eşitlenir, kaydedilmez; şampiyon bırakılınca / durum
  sıfırlanınca (`AbilityManager`) silinir. Parça adı ağaçtaki ilk eşleşme ya da `"govde/sancak"` yolu.
- Savaş sisi: Fabric eşitlemesi varlığı **takip eden** oyunculara gider, hilesiz sis sisteki rakibi takip listesinden çıkarır:
  bayrak yalnız oyuncuyu görebilene ulaşır (ek süzme yok). Sisten çıkınca güncel hâli gelir.
- Klibe bağlı kısa görünürlük (sırttan alıp fırlatma) bayrak değil: minikte `eldeGoster(...).sirttan(parca)`. İkisi birleşir
  (biri gizlerse gizli): Küçük Çekiç'te klip %13'ten fırlatmaya kadar, bayrak kalkan yerde kaldıkça.
- Önizleme: model bayrak kullanıyorsa ModelTest hepsini açıp çapraz ve arkadan çeker (`14-bayrak-*`, sayfada "görünüş bayrağı açık").

### Form başına ayrı model (dönüşümlü şampiyon, Parti 21)

Parça göstermek / gizlemek yetmiyorsa (insan ↔ puma, insan ↔ örümcek: tür değişir; çekiç ↔ top: başka silah ve klip)
ikinci biçim bütünüyle ayrı bir tanımdır; sunucu tarafı `champion/Donusum` (`Tanim.bayrak`):

```java
m.ek(insan(), InsanParcalari::herKare);                  // ilk biçim (her zamanki gibi)
m.bicim(VahsiCadi.BAYRAK_PUMA, "puma", b -> {             // bayrak açıkken bu kurucu: kendi türü, silahı, klipleri
	b.tam(puma(), Puma::new).boy(1.35F).birinciSahisKolu(pumaKolu());
	b.duzVurus(Klipler.PENCE).sirayla(Klipler.SOL_PENCE);
});
```
- Doku `textures/model/<id>_<ek>.png` (`ek` null = ilk biçimin dokusu: Çekiç Mucit'in topu aynı zırhla); betik ikisini de
  üretir (`kaydet(img, "<id>_<ek>")`). `ModelTest` / `model_onizleme.py <id>` ikinci biçimi ayrı sayfa çeker
  (`build/model-onizleme/<id>_<ek>.png`); `ModelAltyapiTest` ikinci biçimin dokusunu da denetler.
- Biçim değişince oynayan klip kesilir (eski modelin kemikleri yeni modelde yok); R'nin klibi değişimden önceki biçimde başlar.

## Animasyon

Sunucu yalnız **tetikleyiciyi** yayınlar (`champion/ModelAnimasyon`): düz vuruş, yetenek yuvası, geri çağırma. Hangi klibin
oynayacağı model dosyasında:

```java
k.duzVurus(Klipler.AGIR_CAPRAZ).sirayla(Klipler.AGIR_TERS, Klipler.AGIR_DIKEY);  // sıralı: her vuruşta sıradaki
k.yuva(0, KILIC_KALDIR);                                     // kendi klibin
k.yuva(2, Klipler.KILIC_DONME).toplam("sure").tekrar("donus");   // yeteneğin verisindeki süre boyunca, o kadar tur
k.yuva(3, Klipler.YERE_VURMA).toplam("gecikme").onizleme(0.3F, 0.45F, 0.7F);   // önizlemede vuruş anını yakala
k.geriCagirma(Klipler.DIZ_COKME);                            // süre = sunucunun kanal süresi; bozulunca kesilir
k.ozel(0, Klipler.AGIR_INDIRME);                             // sunucuda ModelAnimasyon.yayinla(p, OZEL + 0, süre)
```
- **Bağlamadığın tetikleyicide eski davranış kalır** (vanilya kol sallaması). Bağladığında vanilya savurma üçüncü şahısta
  bastırılır; ikisi de kalsın istersen `.vanilyaSavurmaKalsin()`.
- **Süre kodda yazmaz.** Sıra: sunucunun yolladığı süre → `.toplam("anahtar")` → klibin kendi süresi (`<id>.json →
  mcKlipSuresi.<klip>`, yoksa `lol/animasyon.json → mcKlipSuresi.<klip>`). Veride yoksa oyun açılırken hata verir.
- Sırayla vuruş (soldan / sağdan / yukarıdan): `.sirayla(...)`. Şampiyon mantığına bağlı sıra (her ikinci vuruşta ısırık,
  güçlenen vuruş): şampiyon sınıfında `ModelAnimasyon.yayinla(p, OZEL + n, süre)` + `k.ozel(n, klip)`; aynı tick'te gelen
  özel tetik düz vuruş klibinin yerine geçer.
- `.onizleme(oranlar...)` yalnız kontak sayfasını etkiler (varsayılan %20/40/70): vuruş anı 0,63'teyse onu ver.

### Ortak kitaplık (`anim/Klipler`, süreler `lol/animasyon.json`)

| Grup | Klipler |
|---|---|
| Genel (insan + minik) | `KILIC_SAVURMA`, `CIFT_EL_SAVURMA`, `SAPLAMA`, `OK_GERME`, `ATES_ETME`, `BUYU_FIRLATMA`, `YERE_VURMA`, `KANAL` (döngülü), `DONME` (döngülü), `SICRAMA` |
| Ağır silah (insan; Kral Muhafızı) | `AGIR_CAPRAZ`, `AGIR_TERS`, `AGIR_DIKEY` (düz vuruş sırası), `GOGE_KALDIRMA` (Q/R hazırlığı), `AGIR_INDIRME` (güçlenen vuruş), `SIPER`, `KILIC_DONME` (döngülü), `GOKTEN_INDIRME` (indirme ~0,26), `DIZ_COKME` (insanların varsayılan geri çağırması) |
| Mızrak / uzun sap (insan; Hilal Mızrak, Sancak Prensi) | `MIZRAK_KESME` (baş üstünden çapraz, 0,32), `MIZRAK_IKI_EL_SAPLAMA` (alçaktan, 0,32), `MIZRAK_UST_SAPLAMA` (omuz üstünden, 0,3), `MIZRAK_HAZIR_DURUS` (önde yatay, güçlenme), `MIZRAK_YUKARI_SAVURMA` (havaya kaldıran, 0,3), `MIZRAK_ATILIS` (geri yaslanıp 0,57'de hamle) |
| Ağır / uzun silahla tam tur (insan) | `DONEREK_SUPURME` (sağa kurup bir tam tur, süpürme 0,39) |
| Minik (yalnız minikte önizlenir: `MINIK`) | `YUZE_GETIRME` (boru / top / tüfeği yüze getirip nişan, %18 geri tepme; açılar `YUZ_KOL`, `YUZ_SILAH`, `YUZ_DESTEK`), `MINIK_AGIR_INDIRME` / `MINIK_AGIR_CAPRAZ` (iki elle baş üstünden yere, %26; Küçük Çekiç) |
| Yaratık (ortak yaratık kemik adları; `YARATIK`) | `PENCE` (vuruş ~0,36), `SOL_PENCE` (aynası; düz vuruşta `sirayla`), `ISIRIK` (~0,34), `KUKREME` (kafa 0,36'da atılır), `COKME` (döngülü geri çağırma), `OTURMA` (döngülü, kalça yere; iri / basık gövde; kendi kemiklerini eklemek için `Klipler.oturmaTaslak()`) |

Önce `--kitaplik` ile modelinde nasıl durduklarına bak. Kitaplık klibinin süresi şampiyonun `mcKlipSuresi`'nde yazılıysa o
okunur (Kanlı Balta / Sancak Prensi `gokten_indirme`'yi böyle uzatır). Kitaplığa klip eklemek ortak dosyadır (yönetim): süresini
`animasyon.json`'a yaz, `Klipler.HEPSI`'ye (yaratıksa `YARATIK`'a, minikse `MINIK`'e de) ekle.

### Kendi klibin

```java
public static final Klip KUKREME = Klip.ozel("kukreme", AnimationDefinition.Builder.withLength(1)
		.addAnimation("kafa", don(k(0, 0, 0, 0), k(0.25F, -30, 0, 0), k(1, 0, 0, 0)))
		.build());
```
- Yardımcılar `Klip.don / tasi / olcek`, kareler `k` (derece, yumuşak), `kd` (derece, doğrusal), `p` (piksel), `pd` (piksel,
  doğrusal), `o` (ölçek). Uzunluk yazım çizelgesidir (1.0 yaz); gerçek süre veriden.
- Değerler o anki pozun **üstüne eklenir**: klip (0,0,0) ile başlayıp bitsin (döngülüler hariç).
- Kemik adları: insan ve minikte `kok`, `kafa`, `govde`, `sag_kol`, `sol_kol`, `sag_bacak`, `sol_bacak`, `silah` (minikte →
  `sag_silah`); tam modelde kendi kemiklerin (+ `kok`). Kendi klibinde modelde olmayan kemik varsa oyun açılırken hata verir.
- `kok` bütün modeli **ayak hizasından** döndürür / ölçekler. İnsanda gövde hareketini `kok` ile yap.
- Eksenler (derece): kol x− = öne / yukarı kalkar; sağ kol y− = içe, z+ = yana açılır (sol kolda y ve z ters); `kok` x+ = öne
  eğilir; `silah` x− = ucu ileri (kolun doğrultusuna) yatırır, x+ = geriye; **kılıç dikken yana eğme `silah` y ile** (z değil);
  **kılıcı kolun uzantısı yapmak için `silah` x ≈ −88** (göğe kaldırmada da; yoksa namlu arkaya yatar).
- **Klip açıları vanilya tabanına eklenir:** insanda sağ kol eşya tutarken zaten −18°; klipte −162 yazınca toplam −180 olur
  (mızrak arkaya yatar). `poz_sim.py ciz`'e klibin değil **toplam** açıyı ver.
- **Minikte elde tutulanın doğrultusu (φ hesabı):** kol açısı a ve elde tutulanın açısı h için dünyadaki doğrultu φ = a + h
  (0 = yukarı, +90 = öne yatay, −90 = arkaya yatay, ±180 = aşağı). Taban: tutan kol `MinikModel.TUTAN_ACI` (−14,3°) ve elde
  tutulanın kendi duruşu (Küçük Çekiç +14,3°); ekler kol = a − TUTAN_ACI(°), silah = (φ − a) − taban. Kurma / vuruş pozları
  böyle ilk denemede doğru çıkar. Bütün tur boyunca φ'yi kesintisiz say (−110 → −300): Catmull-Rom sayısal ara değer, 360'a
  sarmak yönü ters çevirir. Ağır silahta baş üstü kurma φ −95 (başı kafanın arkasında yatay) kurma gibi, φ −135 "sürükleme"
  gibi okunur.
- Vuruş anını çizelgenin ilk üçte birine koy: hasar tıkla aynı anda işler.
- Hazırlık → vuruş → toparlanma; döngüsüz uzun klipte (diz çökme) giriş / çıkışı ilk ve son %5'e koy (süre kanala gerilir).
- Minikte kısa kol yüze yetişmez: omzu `tasi` ile 2 piksel öne / içe kaydır (`YUZ_OMUZ_*`). Kol + elde tutulanın dönüşünü kâğıtta
  hesapla (ZYX sırası): deneme-yanılma 3 tur sürüyor.

## Birinci şahıs

Kemik klipleri birinci şahısta oynamaz. Görünen: insan + silah → yumruğun yerinde silah, vanilya savurma ve `BirinciSahisElMixin`
silahı taşır; tam / minik → modelin birinci şahıs kolu (ya da hiç). Silahın birinci şahıs duruşu `display.firstperson_righthand`.
Kural: HUD'u ve nişangâhı kapatmasın (kılıç ekranın sağ altında yatık, pençe HUD'un sağında, boru kolun parçası).
- **Minik birinci şahıs kolunda eksenler:** kol çerçevesinde +y ekranın içine, −z ekranda yukarı. Dik modellenmiş alet (sap −y)
  için `elde` duruşunda xRot ≈ 2,0 (0,35'te çekiç başı kameranın arkasında kalır), yRot + sağa (nişangâhtan uzak, ör. 0,45);
  −z'ye uzanan namlu (top) için xRot ≈ 1,25.

## Sayfada neye bakılır

Model kareleri boş oda karesinden ayrılıp yakın kırpılır (minik de hücreyi doldurur; kamera minikte 5,2, ötekilerde 7,5 blok:
yere çakılan çekiç ve göğe kalkan mızrak karede kalır). Satırlar: dört açı · klipler · (kitaplık, taşıma pozları) · sol elli
duruş ve vuruş, yandan yürüme (gövde kuzeye sabit: gerçekten yandan), 20 blok uzaktan, görünüş bayrağı açık (varsa) · kendi
oyuncusunda yürüme, gizlenmiş, birinci şahıs.

- Kamera yönleri: "çapraz" kamera modelin **sağ ön** çaprazında, "yan" **sağında** (oyun dünyasında modelin sağı; model
  dosyasındaki "sağ = −x" model uzayıdır, karıştırma). Klipler sağ ön çaprazdan, sol elli kareler sol ön çaprazdan.
- Dört açı: kırık / havada duran parça, ayakların yere değmesi, ters ya da kaymış doku, sağ-sol karışması.
- Klip kareleri: kol doğru yöne mi, silah gövdeye / kafaya / omuzluğa giriyor mu, ayaklar kayıyor mu, poz toparlanıyor mu.
- Sol elli: silah / elde tutulan sol elde, klip aynalı.
- Yandan yürüme: ayak yere giriyor mu, kuyruk / pelerin / peştamal bacağa giriyor mu.
- 20 blok: siluet okunuyor mu (şapka, tüy, silah, renk lekesi), ince parçalar titriyor mu.
- "gizlenmiş": model yarı saydam; kaybolmamalı, opak da kalmamalı.
- Birinci şahıs: tam / minik modelde insan kolu **yok**; silah ekranı kapatmıyor, vuruşta savruluyor.

## Tuzaklar (pilotlardan)

- **`entityCutout` arka yüzü kırpmaz:** kalınlığı 0 kutunun (tüy, pelerin, püskül, diş) iki yüzü üst üste titrer. Tek yüz ver:
  `addBox(..., EnumSet.of(Direction.WEST))` (yönü kontak sayfasında doğrula).
- **Yuvarlak görünüş** (şapka, kubbe): artı biçimli iki kutu; ikincisine `new CubeDeformation(0, -0.03F, 0)` (üst / alt yüzler
  çakışıp titremesin).
- **Minikte klip konum ofsetleri ×0,55**: piksel yazmak için `x / MinikIskelet.KONUM_OLCEGI`.
- **Ölçek kanalı çocukları da büyütür:** gövdeye verilen ölçek kafa ve kolları da büyütür; şişme / yutkunma için yaprak parça
  (çene, diken ucu) seç. Diken tabanına verilen ölçek ucu da büyütür.
- **Tam modelde bacaklar köke bağlı:** kalçayı indiren klip bacakları taşımaz. Çömelme = `kok` aşağı + bacak katlama (ayak yerde
  kalsın diye açıları hesapla).
- **Eğik zincirde açı:** göğse takılan dikende yerel −y artık "yukarı" değil; dünya açısından ebeveyn eğimlerini düş
  (`YaratikParcalari.goreliAci`).
- **Kemik malzemesi büyük alanda zırh gibi okunur** (kemik omuzluk "zırh", kemik kaş "vizör"): yaratıkta kemik yalnız uçlara.
- **Desen genliği basamaktan (1,0) büyük olmalı**, yoksa yuvarlamada kaybolur; Bayer titreşimi tam genlikte damalı gürültü verir
  (0,7 ile kıs).
- **Yan yüz gölgesi:** oyunda yan yüzler ~%60 gölgelenir; koyu ana renk morun / siyahın koyusuna kayar: tabanı biraz aç
  (`deri_boyayici(parlaklik=0.25)`).
- **Omuzluğa karşı dönüş:** omuzluk kolla birlikte dönerse kol kalkınca takla atıp kafaya / kılıca girer
  (`InsanParcalari.OMUZ_KARSI`).
- **Büyük omuzluk + geniş namlu:** kılıcı omza yatırmak düz kolla her açıda iç içe girer; `MUHAFIZ` ya da `ONDE_DIK` kullan.
- **Kılıç tutuşu:** `TUTUS_DIK`'in y = 5,5'i eli sipere denk getirir; kabza ortası için y ≈ tutuş noktası + 5,5.
- **`ONDE_DIK` uzun sapta yüzü kapatır** (önden bakınca mızrak yüzün tam önünde): mızrak / uzun asa `ASA` ile.
- **`AGIR_TERS` geniş ağızlı silahta** (balta) ağzı yüzün önüne getirir: kullanmadan önce kontak sayfasına bak; Kanlı Balta
  yerine `CIFT_EL_SAVURMA` aldı.
- **Kürk deseni:** sütun başına rastgele faz yakından çakıl taşı gibi, her satırda aynı yukarıdan-aşağı geçiş zebra gibi okunur;
  işe yarayan `kurk_boyayici`'nin kayık sıralı V tutamı (düşey geçiş küçük, V köşeleri büyük).
- **Beyaz malzeme:** merdivenin açık ucu sıkışıksa desen kaybolur, yüzey düz gri görünür; açık uçtaki basamakları aç (beyaz
  ayıda en açık üç basamak 220 / 238 / 252).
- **Koyu zemin üstünde koyu parça kaybolur** (koyu yele önünde yele renkli kulak): parçayı gövde renginde yap, yalnız ucunu koyulaştır.
- **Kafa oranı:** yaratıkta kafa küçük kalırsa kambur / omuz siluete hâkim olur (ayı goril gibi okundu); önden bakışta kafa gövde
  genişliğinin ~yarısı olsun.
- **Ölçekle uzayan parça** (dil, kuyruk): yalnız z ölçeği lazer gibi ince çizgi verir; x / y'yi de 1,5-2 büyüt.
- **Sırt parçası hacmi** (sancak, çanta, kanat): pelerin yürürken arkaya açılır, kol geriye salınır; parçayı bu süpürülen hacmin
  dışına ve omuz pivotu yüksekliğine koy.
- **Elde tutulanın uç parçası** (fitil, kıvılcım, namlu ağzı) kolun doğrultusuna bakarsa kolun içinde kalır: öne çevir (`xRot −0,9`).
- **DokuDenetimi bilerek boş bırakılan yüzü "boyanmamış" sayar:** üstü / altı açık halka (bandana, taç bandı, saç kabuğunun
  altı) için yüzün dış kenarına 1 piksel çerçeve boya (`Tuval.cerceve`): görünüşü de doğru (yalnız kalınlık görünür). Bu
  halkalar kabuktan ≥ 0,2 dışarıda dursun.
- **Minik yüzde bant göz satırına inmesin:** göz kapakları y −5,5..−3'te sabit; bandana / taç bandının alt kenarı ≤ −5,6.
- **Uzun silah karesi:** göğe kalkan mızrak / yere çakılan çekiç eskiden karenin dışına taşıyordu (kamera artık uzakta); taşıyorsa
  `.onizleme(...)` oranını değiştir, "silah görünmüyor" sanma.
- **Tasarım metnine resmî ad sızar:** klip adını ve javadoc'u harekete göre koy (`hucum`, `atilma`, `yelpaze_saplama`), yetenek
  adının (ya da resmî çevirisinin) kendisini yazma; şampiyon sınıfındaki yetenek adları çoğu kez resmî adlara çok yakın.
- `build/run/clientGameTest/screenshots` her gradle test koşusunda silinir: kontak sayfasını hemen üret; iki oturum aynı
  worktree'de test koşamaz.
- Model sınıfında oyuncuya özel alan tutma; `poz` / `herKare` yalnız durumdan okur. Kare başına `new` yok.

## Sık hatalar

- **Model hiç görünmüyor:** sınıf `client/model/sampiyon/` paketinde değil, `@ModelSahibi` yok ya da yanlış şampiyon sınıfı.
- **Oyun açılmıyor, "klibinin süresi veride yok":** `mcKlipSuresi`'ne klibin adını yaz.
- **Mor-siyah silah:** `python araclar/modeller.py <id>` çalışmadı ya da `k.silah("ad")` ile betikteki ad farklı.
- **Doku kaymış / ModelAltyapiTest "doku çakışması" ya da "boyanmamış":** Java'daki `texOffs` / kutu boyutu ile betikteki yer
  tablosu aynı değil, ya da doku boyutu (`LayerDefinition.create(ag, en, boy)`) betikteki resimle farklı.
- **Sol taraf ters dokulu:** sol parçada `.mirror()` unutulmuş (`InsanParcalari.ayna` kendisi yapar).
- **Herkes aynı anda aynı pozu alıyor / titriyor:** modelde oyuncuya özel alan tutulmuş.
- **Klip başlıyor ama kol iki kez oynuyor:** `.vanilyaSavurmaKalsin()` gereksiz eklenmiş.
- **Tam / minik modelde eldeki gerçek eşya havada:** maç dışında bilinen sınır.

## Altyapı haritası (değiştirmeden önce)

| Dosya | İş |
|---|---|
| `Modeller`, `ModelSahibi`, `ModelTanimi`, `ModelKurucu`, `ModelKaydi`, `Baglama` | kayıt (paket taraması), tarif, süre çözümü, önizleme kareleri |
| `InsanParcalari`, `TasimaPozu`, `InsanPozu` | insan ek parçaları (diken, yuvarlak / kürk omuzluk, hayvan başlığı, sırt sancağı) ve canlanması, taşıma pozları |
| `MinikIskelet`, `MinikModel` | minik iskelet, elde tutulan, göz kapakları, saç kabuğu, örgü; ortak sürekli hareket, `sarkit`, `eldeGoster`, `seyrek` |
| `YaratikParcalari` | diken, katlı yüzgeç, kürk tutamı, eğik zincir açısı |
| `NesneParcalari` | her türün eşya / nesne parçaları: küre (bomba, büyü küresi), yuvarlak kalkan, kıvılcım |
| `GorunusKurali` (+ sunucu `champion/ModelBayraklari`) | görünüş bayrağı: `k.gizle` / `k.goster` |
| `DokuDenetimi` | model ↔ doku yerleşimi denetimi (ModelAltyapiTest) |
| `ModelCizimi` | çizim durumuna yazma: model, klip, silah, etiket yüksekliği, birinci şahıs |
| `ModelKatmani`, `EkModel`, `VarlikModeli` | çizim; türlerin tabanı |
| `anim/Klip`, `PisirilmisKlip`, `KlipOnbellegi`, `Klipler`, `AnimasyonDurumu` | klip biçimi, modele bağlama (silah takma adı), kitaplık, kim ne oynuyor |
| `mixin/PlayerModelMixin`, `ElEsyasiKatmaniMixin`, `BirinciSahisElMixin`, `BirinciSahisSilahMixin`, `AvatarRendererMixin` | oyuncu modeline klip / gizleme, silah kemiği, birinci şahıs |
| `champion/ModelAnimasyon` (sunucu), `lol/animasyon.json` | tetikleyici yayını, süreler |
| `ModelTest` (önizleme; bayrak karesi dahil), `ModelAltyapiTest` (ölçüm + doku denetimi, @hizli), `ModelOlcumTest` (kare hızı) | testler |
| `araclar/model_onizleme.py`, `araclar/poz_sim.py`, `araclar/modeller.py` | kontak sayfası, kaba poz simülasyonu, doku üretimi |
