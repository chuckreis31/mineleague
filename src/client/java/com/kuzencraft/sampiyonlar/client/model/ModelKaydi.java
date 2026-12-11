package com.kuzencraft.sampiyonlar.client.model;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Bir şampiyonun kurulmuş 3B görünüşü ({@link ModelKurucu} üretir, {@link Modeller} saklar). Açılışta bir kez kurulur,
 * sonra değişmez; çizim yolu buradan yalnız okur.
 */
public final class ModelKaydi {
	/** Model türü (docs/arge/11_3b_model_plani.md). */
	public enum Tur {
		/** Oyuncu modeli + ek parçalar + elde silah. */
		INSAN,
		/** Oyuncu modeli gizli, yerine şampiyonun kendi modeli (yaratıklar). */
		TAM,
		/** Oyuncu modeli gizli, yerine {@link MinikIskelet} üstüne kurulu model. */
		MINIK
	}

	public final String sampiyon;
	public final Tur tur;
	/** {@code textures/model/<şampiyon>.png} (ek parçaların ya da gövdenin dokusu). */
	public final Identifier doku;
	final @Nullable EkModel ek;
	final @Nullable VarlikModeli govde;
	/** Görünen modelin boyu (blok, ölçek 1'de); 0 = oyuncu boyu (çarpışma kutusu). Can çubuğu ve etiket buna göre. */
	public final float boy;
	final @Nullable String silah, yanSilah;
	final Baglama[] baglamalar;
	/** Birinci şahıs kolu (sağ, sol); null = el çizilmez. Yalnız oyuncu modeli gizli türlerde kullanılır. */
	final Model.@Nullable Simple[] birinciSahisKolu;

	/** Görünüş bayraklarının birleşik maskesi ({@link ModelKurucu#gizle}; önizleme bu bitleri açıp çeker); 0 = yok. */
	public int bayrakMaskesi;

	/** İkinci biçimler ({@link ModelKurucu#bicim}) ve açan bayrakları; yoksa null. */
	@Nullable ModelKaydi[] bicimler;
	int @Nullable [] bicimBayraklari;
	/** İkinci biçimse eki (önizleme adı); ilk biçimde null. */
	public @Nullable String bicimEki;

	/** İnsan türünde sürekli poz ({@link ModelKurucu#insanPozu}); null = vanilya pozu. Kurulurken bir kez yazılır. */
	@Nullable InsanPozu insanPozu;

	private @Nullable RenderType kesik, saydam;
	private @Nullable ItemStack silahEsyasi, yanSilahEsyasi;

	ModelKaydi(String sampiyon, String dokuAdi, Tur tur, @Nullable EkModel ek, @Nullable VarlikModeli govde, float boy, @Nullable String silah,
			@Nullable String yanSilah, Baglama[] baglamalar, Model.@Nullable Simple[] birinciSahisKolu) {
		this.sampiyon = sampiyon;
		this.tur = tur;
		this.doku = Sampiyonlar.id("textures/model/" + dokuAdi + ".png");
		this.ek = ek;
		this.govde = govde;
		this.boy = boy;
		this.silah = silah;
		this.yanSilah = yanSilah;
		this.baglamalar = baglamalar;
		this.birinciSahisKolu = birinciSahisKolu;
	}

	/** Varlığın görünüş bayraklarına göre çizilecek biçim (dönüşümlü şampiyonun ikinci formu); yoksa kendisi. */
	public ModelKaydi bicim(int bayraklar) {
		if (bicimler == null) return this;
		for (int i = 0; i < bicimler.length; i++) if ((bayraklar & (1 << bicimBayraklari[i])) != 0) return bicimler[i];
		return this;
	}

	/** İkinci biçimler (önizleme, doku denetimi); yoksa boş. */
	public java.util.List<ModelKaydi> bicimler() {
		return bicimler == null ? java.util.List.of() : java.util.List.of(bicimler);
	}

	/** {@link #bicimler}'in sıradaki bayrağı. */
	public int bicimBayragi(int sira) {
		return bicimBayraklari[sira];
	}

	/** Oyuncu modeli (ve zırhı) gizlenip yerine {@link #govde} mi çiziliyor? */
	public boolean oyuncuModeliGizli() {
		return govde != null;
	}

	/** İnsan türünde sürekli poz (silah taşıma, nefes); yoksa null. */
	public @Nullable InsanPozu insanPozu() {
		InsanPozu test = TasimaPozu.testPoz;
		return test != null && tur == Tur.INSAN && silah != null ? test : insanPozu;
	}

	/** Tetikleyicinin klip bağlaması; şampiyon bağlamadıysa null (eski davranış: vanilya kol sallaması). */
	public @Nullable Baglama baglama(int tetik) {
		return tetik >= 0 && tetik < baglamalar.length ? baglamalar[tetik] : null;
	}

	/** Çizim türü (önbellekli): normalde kesikli, gizlenmiş oyuncunun kendine / çalıdaki dosta görünen hayaleti için saydam. */
	RenderType cizimTuru(boolean hayalet) {
		if (hayalet) {
			if (saydam == null) saydam = RenderTypes.entityTranslucent(doku);
			return saydam;
		}
		if (kesik == null) kesik = RenderTypes.entityCutout(doku);
		return kesik;
	}

	/**
	 * Elde çizilen silah: gerçek eşya değildir, envantere girmez; yalnız çizim durumuna konan, {@code ITEM_MODEL} bileşeni
	 * {@code assets/sampiyonlar/items/silah/<ad>.json}'a bakan istemci yığını. @return yoksa null
	 */
	public @Nullable ItemStack silah(boolean anaEl) {
		if (anaEl) {
			if (silah != null && silahEsyasi == null) silahEsyasi = esya(silah);
			return silahEsyasi;
		}
		if (yanSilah != null && yanSilahEsyasi == null) yanSilahEsyasi = esya(yanSilah);
		return yanSilahEsyasi;
	}

	private static ItemStack esya(String ad) {
		ItemStack e = new ItemStack(Items.STICK);
		e.set(DataComponents.ITEM_MODEL, Sampiyonlar.id("silah/" + ad));
		return e;
	}

	Model.@Nullable Simple birinciSahisKolu(HumanoidArm kol) {
		return birinciSahisKolu == null ? null : birinciSahisKolu[kol == HumanoidArm.RIGHT ? 0 : 1];
	}
}
