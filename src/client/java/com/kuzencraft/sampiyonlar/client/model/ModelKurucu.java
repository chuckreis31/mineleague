package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.client.model.anim.Klip;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.jspecify.annotations.Nullable;

/**
 * {@link ModelTanimi#kur}'un yazdığı tarif: şampiyonun model türü, silahı ve klip bağlamaları. Üç türden <b>en çok biri</b>
 * seçilir; hiçbiri seçilmezse şampiyon düz oyuncu modeliyle kalır (yalnız silah ve klip de olabilir):
 * <ul>
 *   <li>{@link #ek}: insan; oyuncu modelinin üstüne ek parçalar.</li>
 *   <li>{@link #tam}: yaratık; oyuncu modeli gizlenir, yerine kendi modeli.</li>
 *   <li>{@link #minik}: {@link MinikIskelet} üstüne kurulu kısa model.</li>
 * </ul>
 */
public final class ModelKurucu {
	private final String sampiyon;
	private ModelKaydi.Tur tur = ModelKaydi.Tur.INSAN;
	private @Nullable EkModel ek;
	private @Nullable VarlikModeli govde;
	private float boy;
	private @Nullable String silah, yanSilah;
	private final Baglama[] baglamalar = new Baglama[ModelAnimasyon.TETIK_SAYISI];
	private Model.@Nullable Simple[] kol;
	private @Nullable InsanPozu insanPozu;
	private final java.util.List<Object[]> gorunusler = new java.util.ArrayList<>();
	/** Doku adı: {@code textures/model/<dokuAdi>.png} (ikinci biçimde {@code <id>_<ek>}). */
	private final String dokuAdi;
	private final java.util.List<ModelKaydi> bicimler = new java.util.ArrayList<>();
	private final java.util.List<Integer> bicimBayraklari = new java.util.ArrayList<>();

	ModelKurucu(String sampiyon) {
		this(sampiyon, sampiyon);
	}

	private ModelKurucu(String sampiyon, String dokuAdi) {
		this.sampiyon = sampiyon;
		this.dokuAdi = dokuAdi;
	}

	// --- İkinci biçim (dönüşümlü şampiyon, Parti 21) --------------------------------------------------------------------

	/**
	 * Görünüş bayrağı açıkken bu modelin yerine <b>bütünüyle başka bir model</b> çizilir: dönüşümlü şampiyonun ikinci formu
	 * (insan ↔ puma, insan ↔ örümcek: türü de değişebilir; çekiç ↔ top: aynı ek parçalar, başka silah). {@code kur} ikinci
	 * biçimi ayrı bir kurucuya anlatır (türü, silahı, klipleri kendine). Sunucu tarafı {@code champion/Donusum}
	 * ({@code Tanim.bayrak}); parça gösterip gizlemek yetiyorsa {@link #goster} / {@link #gizle} yeter.
	 * @param ek doku eki: ikinci biçimin dokusu {@code textures/model/<id>_<ek>.png} ({@code araclar/model/<id>.py} üretir);
	 *           null = ilk biçimin dokusu (aynı ek parçalar)
	 */
	public ModelKurucu bicim(int bayrak, @Nullable String ek, java.util.function.Consumer<ModelKurucu> kur) {
		if (bayrak < 0 || bayrak > 30) throw new IllegalArgumentException(sampiyon + " modeli: biçim bayrağı 0-30 olmalı");
		ModelKurucu b = new ModelKurucu(sampiyon, ek == null ? dokuAdi : sampiyon + "_" + ek);
		kur.accept(b);
		ModelKaydi k = b.bitir();
		k.bicimEki = ek == null ? "b" + bayrak : ek;
		bicimler.add(k);
		bicimBayraklari.add(bayrak);
		return this;
	}

	// --- Model türü ----------------------------------------------------------------------------------------------------

	/** İnsan: ek parçalar ({@link EkModel}; kökte {@code kafa/govde/sag_kol/sol_kol/sag_bacak/sol_bacak} kemikleri). */
	public ModelKurucu ek(LayerDefinition tanim) {
		return ek(tanim, null);
	}

	/**
	 * @param herKare her çizimde ek parçaların pozunu durumdan ayarlar (sallanan halka, nefes alan omuzluk); kemik pozları
	 * kopyalanmış gelir, yalnız kendi alt parçalarına dokun. Oyuncuya özel bilgi yalnız durumdan okunur.
	 */
	public ModelKurucu ek(LayerDefinition tanim, @Nullable BiConsumer<ModelPart, AvatarRenderState> herKare) {
		tekTur();
		ek = new EkModel(tanim.bakeRoot(), herKare, sampiyon);
		return this;
	}

	/** Yaratık: oyuncu modelinin yerine {@code yap}'ın kurduğu model (ayaklar y = 24, öne −Z). Boyu {@link #boy} ile bildir. */
	public ModelKurucu tam(LayerDefinition tanim, Function<ModelPart, ? extends VarlikModeli> yap) {
		tekTur();
		tur = ModelKaydi.Tur.TAM;
		govde = yap.apply(tanim.bakeRoot());
		return this;
	}

	/** Minik: {@link MinikIskelet#govde()} + şampiyonun eklediği parçalar; ortak yürüme / bakış ({@link MinikModel}). */
	public ModelKurucu minik(MeshDefinition ag) {
		return minik(ag, MinikModel::new);
	}

	/** Minik, şampiyona özel sürekli hareketle ({@link MinikModel#minikPoz}). */
	public ModelKurucu minik(MeshDefinition ag, Function<ModelPart, ? extends MinikModel> yap) {
		tekTur();
		tur = ModelKaydi.Tur.MINIK;
		govde = yap.apply(LayerDefinition.create(ag, MinikIskelet.DOKU_EN, MinikIskelet.DOKU_BOY).bakeRoot());
		if (boy == 0) boy = MinikIskelet.BOY;
		if (kol == null) birinciSahisKolu(MinikIskelet.birinciSahisKolu());
		return this;
	}

	/**
	 * İnsan türünde oyuncu modelinin sürekli pozu (silahı omuzda taşıma, duruşta nefes, yürürken kolun sallanmaması):
	 * vanilya pozundan sonra, klipten önce uygulanır ({@link InsanPozu}). Tam / minik modelde kullanılmaz (onların
	 * {@code poz} / {@code minikPoz}'u var).
	 */
	public ModelKurucu insanPozu(InsanPozu poz) {
		this.insanPozu = poz;
		return this;
	}

	private void tekTur() {
		if (ek != null || govde != null) throw new IllegalStateException(sampiyon + " modeli: ek / tam / minik'ten yalnız biri seçilir");
	}

	/** Görünen modelin boyu (blok): can çubuğu ve isim etiketi tepesine oturur. Verilmezse oyuncu boyu (minikte iskeletin boyu). */
	public ModelKurucu boy(float blok) {
		this.boy = blok;
		return this;
	}

	/**
	 * Tam / minik modelde birinci şahısta insan kolunun yerine çizilecek kol: kökünde {@code sag_kol} ve {@code sol_kol}
	 * (omuz (∓5, 2, 0), kutu aşağı doğru ~10 piksel; oyuncu kolunun yerine oturur). Doku modelin dokusu. Verilmezse tam
	 * modelde birinci şahısta el görünmez.
	 */
	public ModelKurucu birinciSahisKolu(LayerDefinition tanim) {
		ModelPart kok = tanim.bakeRoot();
		kol = new Model.Simple[] {new Model.Simple(kok.getChild("sag_kol"), t -> null), new Model.Simple(kok.getChild("sol_kol"), t -> null)};
		return this;
	}

	// --- Görünüş bayrakları (biçim değiştiren yetenekler) ---------------------------------------------------------------

	/**
	 * Sunucunun görünüş bayrağı ({@code champion/ModelBayraklari}, şampiyon sınıfında {@code BAYRAK_<AD>}) açıkken bu parça
	 * gizlenir: sancak yere dikili → sırttaki sancak, kalkan fırlatıldı → sırttaki kalkan. {@code parca} parça adı (ağaçtaki
	 * ilk eşleşme) ya da {@code "govde/sancak"} gibi yol; çocukları da gizlenir. Model kendi kodunda aynı parçayı klibe göre
	 * gizliyorsa ikisi birleşir (biri gizlerse gizli). Yalnız görüntüdür; sunucu kuralı ayrı.
	 */
	public ModelKurucu gizle(String parca, int bayrak) {
		gorunusler.add(new Object[] {parca, bayrak, true});
		return this;
	}

	/** {@link #gizle}'nin tersi: parça yalnız bayrak açıkken görünür (ör. yetenek süresince beliren zırh, ikinci biçim). */
	public ModelKurucu goster(String parca, int bayrak) {
		gorunusler.add(new Object[] {parca, bayrak, false});
		return this;
	}

	// --- Silah ---------------------------------------------------------------------------------------------------------

	/**
	 * Ana elde çizilen silah: {@code assets/sampiyonlar/items/silah/<ad>.json} ({@code araclar/model/<id>.py} üretir).
	 * Yalnız görüntü: envantere eşya verilmez, oyuncu gerçek bir eşya tutuyorsa o çizilir. Üçüncü şahısta insan modelinde,
	 * birinci şahısta her türde.
	 */
	public ModelKurucu silah(String ad) {
		this.silah = ad;
		return this;
	}

	/** Öbür elde çizilen ikinci silah (çift tabanca, çift hançer, kalkan). */
	public ModelKurucu yanSilah(String ad) {
		this.yanSilah = ad;
		return this;
	}

	// --- Klip bağlamaları ----------------------------------------------------------------------------------------------

	/** Düz vuruş klibi; süre sunucunun saldırı aralığından (saldırı hızıyla hızlanır). */
	public Baglama duzVurus(Klip klip) {
		return bagla(ModelAnimasyon.DUZ_VURUS, klip);
	}

	/** Yetenek yuvası (0 Q, 1 W, 2 E, 3 R) klibi. */
	public Baglama yuva(int yuva, Klip klip) {
		if (yuva < 0 || yuva > 3) throw new IllegalArgumentException(sampiyon + " modeli: yuva 0-3 olmalı");
		return bagla(yuva, klip);
	}

	/** Geri çağırma (B) klibi; süre sunucunun kanal süresinden. Döngülü klip ver (ör. {@code Klipler.KANAL}). */
	public Baglama geriCagirma(Klip klip) {
		return bagla(ModelAnimasyon.GERI_CAGIRMA, klip);
	}

	/** Şampiyona özel tetikleyici (sunucuda {@code ModelAnimasyon.yayinla(p, ModelAnimasyon.OZEL + n, sure)}; n = 0..7). */
	public Baglama ozel(int n, Klip klip) {
		if (n < 0 || ModelAnimasyon.OZEL + n >= ModelAnimasyon.TETIK_SAYISI) throw new IllegalArgumentException(sampiyon + " modeli: özel tetikleyici 0-7 olmalı");
		return bagla(ModelAnimasyon.OZEL + n, klip);
	}

	private Baglama bagla(int tetik, Klip klip) {
		if (baglamalar[tetik] != null) throw new IllegalStateException(sampiyon + " modeli: tetikleyici " + tetik + " iki kez bağlandı");
		return baglamalar[tetik] = new Baglama(klip);
	}

	/** Yazım hatası açılışta çıksın: şampiyonun kendi klibindeki her kemik modelde olmalı (ortak klipte eksik kemik atlanır). */
	private void kemikleriDogrula(Klip klip) {
		if (govde != null) {
			govde.dogrula(klip);
		} else if (!klip.ortak) {
			for (String kemik : klip.tanim.boneAnimations().keySet()) {
				if (!OYUNCU_KEMIKLERI.contains(kemik)) {
					throw new IllegalStateException(sampiyon + " modeli: '" + klip.ad + "' klibindeki '" + kemik
							+ "' oyuncu modelinde yok (" + String.join(", ", OYUNCU_KEMIKLERI) + ")");
				}
			}
		}
	}

	private static final java.util.List<String> OYUNCU_KEMIKLERI =
			java.util.List.of(Klip.KOK, "kafa", "govde", "sag_kol", "sol_kol", "sag_bacak", "sol_bacak", Klip.SILAH);

	ModelKaydi bitir() {
		for (int i = 0; i < baglamalar.length; i++) {
			if (baglamalar[i] == null) continue;
			baglamalar[i].coz(sampiyon, i);
			for (int j = 0; j < baglamalar[i].klipSayisi(); j++) kemikleriDogrula(baglamalar[i].klip(j));
		}
		if (insanPozu != null && govde != null) throw new IllegalStateException(sampiyon + " modeli: insanPozu yalnız insan türünde");
		ModelKaydi kayit = new ModelKaydi(sampiyon, dokuAdi, tur, ek, govde, boy, silah, yanSilah, baglamalar, govde == null ? null : kol);
		if (!bicimler.isEmpty()) {
			kayit.bicimler = bicimler.toArray(new ModelKaydi[0]);
			kayit.bicimBayraklari = bicimBayraklari.stream().mapToInt(Integer::intValue).toArray();
		}
		kayit.insanPozu = insanPozu;
		if (!gorunusler.isEmpty()) {
			if (ek == null && govde == null) throw new IllegalStateException(sampiyon + " modeli: görünüş bayrağı için ek / tam / minik model gerekir");
			ModelPart kok = ek != null ? ek.root() : govde.kok;
			GorunusKurali[] kurallar = new GorunusKurali[gorunusler.size()];
			for (int i = 0; i < kurallar.length; i++) {
				Object[] g = gorunusler.get(i);
				kurallar[i] = GorunusKurali.coz(sampiyon, kok, (String) g[0], (Integer) g[1], (Boolean) g[2]);
				kayit.bayrakMaskesi |= kurallar[i].maske();
			}
			if (ek != null) ek.gorunus = kurallar;
			else govde.gorunus = kurallar;
		}
		return kayit;
	}
}
