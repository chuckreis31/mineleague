package com.kuzencraft.sampiyonlar.client.model.anim;

import com.kuzencraft.sampiyonlar.client.SampiyonRenderState;
import com.kuzencraft.sampiyonlar.client.model.Baglama;
import com.kuzencraft.sampiyonlar.client.model.ModelKaydi;
import com.kuzencraft.sampiyonlar.client.model.Modeller;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.Nullable;

/**
 * İstemci: hangi varlık şu an hangi klibi oynuyor. Sunucunun bildirimi ({@code champion/ModelAnimasyon} →
 * {@code EfektPayload.ANIMASYON}) {@link #al}'a gelir; şampiyonun model dosyasındaki bağlama klibi ve süresini seçer.
 * Çizim durumu çıkarılırken {@link #yaz} o anki klip zamanını duruma koyar, modeller oradan okur (çizim ertelemeli olduğu
 * için model burayı doğrudan okumaz). Varlık başına tek klip: yeni tetikleyici eskisinin yerine geçer.
 * <p>Varlık kimliğine bağlı durum: {@code IstemciDurumu.sifirla()} temizler.
 */
public final class AnimasyonDurumu {
	private static final class Oynayan {
		int tetik;
		Klip klip;
		/** Klibi başlatan model (şampiyon değişince eski modelin klibi yenisine uygulanmasın); testOynat'ta null. */
		@Nullable ModelKaydi kayit;
		/** Varlığın {@code tickCount}'una göre başlangıç. */
		int baslangic;
		float toplamTick, turTick;
		boolean vanilyaSavurma;
	}

	private static final Int2ObjectMap<Oynayan> OYNAYANLAR = new Int2ObjectOpenHashMap<>();
	/** Sıralı bağlamada ({@code Baglama.sirayla}) varlığın kaçıncı klipte olduğu (düz vuruş: soldan / sağdan / yukarıdan). */
	private static final Int2IntMap SIRA = new Int2IntOpenHashMap();

	/** Testler için: kaç klip başlatıldı. */
	public static volatile int baslatilan;
	/**
	 * Önizleme (ModelTest) için: ≥ 0 ise oynayan her klip bu ilerleme oranında (0..1) dondurulur; kare zamanlamasına bağlı
	 * olmadan aynı görüntü alınır. Oyunda hep -1.
	 */
	public static volatile float testOran = -1;
	/** Önizleme için: ≥ 0 ise sıralı bağlamada her zaman bu sıradaki klip oynar (sayaç ilerlemez). Oyunda hep -1. */
	public static volatile int testSira = -1;

	private AnimasyonDurumu() {}

	/** Sunucu bildirimi. @param sureTick 0 = veriden, -1 = bu tetikleyicinin klibi oynuyorsa kes */
	public static void al(int varlik, int tetik, int sureTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		if (sureTick < 0) {
			Oynayan o = OYNAYANLAR.get(varlik);
			if (o != null && o.tetik == tetik) OYNAYANLAR.remove(varlik);
			return;
		}
		Entity e = mc.level.getEntity(varlik);
		if (e == null) return;
		ModelKaydi k = Modeller.get(e);
		Baglama b = k == null ? null : k.baglama(tetik);
		if (b == null) return; // şampiyon bu tetikleyiciyi bağlamadı: eski davranış
		if (OYNAYANLAR.size() > 48) supur(mc);
		Oynayan o = OYNAYANLAR.get(varlik);
		if (o == null) OYNAYANLAR.put(varlik, o = new Oynayan());
		int sira = 0;
		if (b.klipSayisi() > 1) {
			if (testSira >= 0) {
				sira = testSira;
			} else {
				sira = SIRA.get(varlik);
				SIRA.put(varlik, (sira + 1) % b.klipSayisi());
			}
		}
		o.tetik = tetik;
		o.klip = b.klip(sira);
		o.kayit = k;
		o.baslangic = e.tickCount;
		o.toplamTick = Math.max(1, b.toplamTick(tetik, sureTick));
		o.turTick = Math.max(1, b.turTick(o.toplamTick));
		o.vanilyaSavurma = b.vanilyaSavurma();
		baslatilan++;
	}

	/** Önizleme (ModelTest): bağlama olmadan bir klibi bu varlıkta oynatır (kitaplığın bütün kliplerini denemek için). */
	public static void testOynat(Entity e, Klip klip) {
		Oynayan o = OYNAYANLAR.get(e.getId());
		if (o == null) OYNAYANLAR.put(e.getId(), o = new Oynayan());
		o.tetik = -1;
		o.klip = klip;
		o.kayit = null;
		o.baslangic = e.tickCount;
		o.toplamTick = o.turTick = 20;
		o.vanilyaSavurma = false;
	}

	/** Dünyadan çıkmış varlıkların kayıtları (klibi bitmeden görüşten çıkanlar) birikmesin. */
	private static void supur(Minecraft mc) {
		OYNAYANLAR.int2ObjectEntrySet().removeIf(en -> mc.level.getEntity(en.getIntKey()) == null);
		SIRA.int2IntEntrySet().removeIf(en -> mc.level.getEntity(en.getIntKey()) == null);
	}

	/**
	 * Çizim durumu çıkarılırken: oynayan klibi ve o anki zamanını duruma yazar. Klip bitmişse kaydı siler.
	 * @return klip oynuyor ve vanilya kol sallaması bastırılmalı mı
	 */
	public static boolean yaz(Entity e, AvatarRenderState s, float kesir) {
		SampiyonRenderState ek = (SampiyonRenderState) s;
		Oynayan o = OYNAYANLAR.get(e.getId());
		if (o == null) {
			ek.sampiyonlar$klip(null, 0, false);
			return false;
		}
		float gecen = e.tickCount + kesir - o.baslangic;
		if (testOran >= 0) gecen = testOran * o.toplamTick;
		// şampiyon klip sürerken değişti: eski modelin klibi (ör. minik 'sag_silah') yeni modele uygulanamaz
		boolean modelDegisti = o.kayit != null && o.kayit != ek.sampiyonlar$model();
		if (modelDegisti || gecen < 0 || gecen >= o.toplamTick && testOran < 0) {
			OYNAYANLAR.remove(e.getId());
			ek.sampiyonlar$klip(null, 0, false);
			return false;
		}
		// Yazım çizelgesine çevir: bir tur = klibin tanım uzunluğu
		float oran = o.klip.dongulu() ? gecen / o.turTick : Math.min(1, gecen / o.turTick);
		ek.sampiyonlar$klip(o.klip, oran * o.klip.tanim.lengthInSeconds(), s.mainArm == HumanoidArm.LEFT);
		return !o.vanilyaSavurma;
	}

	/** Bu varlığın oynayan klibi (testler); yoksa null. */
	public static @Nullable Klip oynayan(int varlik) {
		Oynayan o = OYNAYANLAR.get(varlik);
		return o == null ? null : o.klip;
	}

	/** Oynayan klibin toplam süresi (tick; testler); yoksa 0. */
	public static float toplamTick(int varlik) {
		Oynayan o = OYNAYANLAR.get(varlik);
		return o == null ? 0 : o.toplamTick;
	}

	public static int oynayanSayisi() {
		return OYNAYANLAR.size();
	}

	/** Bağlantı kesilince / yeni dünyada ({@code IstemciDurumu}): kimlikler başka dünyada başka varlıklara ait. */
	public static void sifirla() {
		OYNAYANLAR.clear();
		SIRA.clear();
	}

	static {
		MacDurumu.kanca("AnimasyonDurumu.testOran", () -> testOran = -1);
		MacDurumu.kanca("AnimasyonDurumu.testSira", () -> testSira = -1);
		MacDurumu.kanca("AnimasyonDurumu.baslatilan", () -> baslatilan = 0);
	}
}
