package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.network.OlumOzetiPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * Ölüm özeti (LoL'deki Death Recap). Şampiyon oyuncunun aldığı her hasar (bizim hattımız {@link Hasar} ve vanilla
 * kaynaklar) kaynak, yetenek yuvası ve hasar türüyle kısa bir halka tampona yazılır ({@code mixin/OlumOzetiMixin}
 * hurtServer içinde can + kalkan farkını ölçer). Maçta ölünce son {@link #PENCERE} tick'in özeti yalnız ölen oyuncuya
 * gider ({@link OlumOzetiPayload}); istemcide ölüm ekranında panel ({@code OlumOzetiHud}).
 * <p>
 * Hangi yetenek: bizim hattımız hasarın türünü ve otomatik saldırı / ek hasar / yetenek olduğunu {@link #baslat} ile
 * bildirir. Yetenek hasarı şampiyonun son kullandığı yeteneğe yazılır ({@link #yetenekKullanildi}; anlık hasar o an,
 * mermi ve süreli alanlar sonradan); son {@link #YETENEK_PENCERE} tick'te yetenek kullanmadıysa pasif sayılır.
 */
public final class OlumOzeti {
	/** Özete giren süre: son 10 sn (LoL). */
	public static final int PENCERE = 200;
	/** Gecikmeli yetenek hasarının son kullanılan yeteneğe yazılacağı süre. */
	static final int YETENEK_PENCERE = 120;
	private static final int EN_COK_KAYIT = 256;

	/** Bir hasar anı. */
	record Kayit(long tick, UUID kaynakId, int kaynakTur, Component kaynakAd, String sampiyon, Champion c, int yuva,
			Component satirAd, int tur, float miktar, float kalkan) {}

	private static final Map<UUID, ArrayDeque<Kayit>> KAYITLAR = new HashMap<>();
	/** Oyuncu → {son kullandığı yetenek yuvası, tick}. */
	private static final Map<UUID, long[]> SON_YETENEK = new HashMap<>();

	/** Bağlam: şu an bizim hattımızdan geçen hasarın türü ve yuvası (iç içe hasarlar için yığın gibi geri yüklenir). */
	private static int baglam;
	/** {@link #baslat} yuvası: yetenek (son kullanılan yeteneğe ya da pasife çözülür). */
	public static final int YETENEK = -1;

	private OlumOzeti() {}

	// --- Hasar hattından bağlam ---

	/**
	 * Bizim hattımız hasarı uygulamadan önce çağırır. @param yuva {@link OlumOzetiPayload#OTOMATIK}, {@link OlumOzetiPayload#EK}
	 * ya da {@link #YETENEK} @return önceki bağlam ({@link #bitir}'e ver)
	 */
	public static int baslat(Hasar.Tur tur, int yuva) {
		int once = baglam;
		baglam = 1 + tur.ordinal() + (yuva + 2) * 8;
		return once;
	}

	public static void bitir(int once) {
		baglam = once;
	}

	/** Şampiyon bir yetenek kullanıyor (AbilityManager): gecikmeli hasarlar buna yazılır. */
	public static void yetenekKullanildi(ServerPlayer p, int yuva) {
		SON_YETENEK.put(p.getUUID(), new long[] {yuva, tick(p)});
	}

	/**
	 * Oyuncunun son kullandığı yetenek yuvası; son {@code pencere} tick'te yetenek kullanmadıysa -1 (rünler: Doruk Büyüsü'nün
	 * "ulti hasarı" kuralı, gecikmeli hasar bu kuralla son yeteneğe yazılır).
	 */
	public static int sonYetenek(ServerPlayer p, int pencere) {
		long[] son = SON_YETENEK.get(p.getUUID());
		return son != null && tick(p) - son[1] <= pencere ? (int) son[0] : -1;
	}

	private static long tick(Entity e) {
		return e.level().getServer() == null ? 0 : e.level().getServer().getTickCount();
	}

	// --- Kayıt ---

	/** hurtServer: hasar işlendi, ölüm kontrolünden önce (mixin). @param can kaybedilen can @param kalkan emilen kalkan */
	public static void kaydet(ServerPlayer hedef, DamageSource kaynak, float can, float kalkan) {
		if (can + kalkan <= 0.001F || Hasar.statlar(hedef) == null) return;
		Entity e = kaynak.getEntity() != null ? kaynak.getEntity() : kaynak.getDirectEntity();
		int tur, yuva;
		if (baglam != 0) {
			tur = (baglam - 1) % 8;
			yuva = (baglam - 1) / 8 - 2;
		} else {
			// Vanilla kaynak: büyü (fıskiye, iksir) büyü; varlıksız çevre (düşme, lav, boşluk) gerçek; yaratık/ok fiziksel
			tur = kaynak.is(DamageTypeTags.WITCH_RESISTANT_TO) ? OlumOzetiPayload.BUYU
					: e == null ? OlumOzetiPayload.GERCEK : OlumOzetiPayload.FIZIKSEL;
			yuva = e == null ? OlumOzetiPayload.YOK : OlumOzetiPayload.OTOMATIK;
		}
		ekle(hedef, e, kaynak, tur, yuva, can + kalkan, kalkan);
	}

	/** Bizim hattımızın kendi kalkanları (Rünik Kalkan, büyü kalkanı) hurtServer'dan önce emdi. */
	public static void emildi(LivingEntity hedef, Entity kaynak, float miktar, Hasar.Tur tur, int yuva) {
		if (!(hedef instanceof ServerPlayer sp) || miktar <= 0.001F || Hasar.statlar(sp) == null) return;
		ekle(sp, kaynak, null, tur.ordinal(), yuva, miktar, miktar);
	}

	private static void ekle(ServerPlayer hedef, Entity e, DamageSource kaynak, int tur, int yuva, float miktar, float kalkan) {
		long simdi = tick(hedef);
		int kaynakTur;
		Component kaynakAd;
		String sampiyon = "";
		Champion c = null;
		UUID id = e == null ? null : e.getUUID();
		// Kaynağın kimliği asıl şampiyonudur: ödünç kit sürerken de (Viego bir bedeni ele geçirmişken) öldüren Viego görünür
		PlayerState ps = e instanceof ServerPlayer sp ? AbilityManager.asilDurum(sp) : null;
		if (ps != null && ps.sampiyon != null) {
			kaynakTur = OlumOzetiPayload.SAMPIYON;
			c = ps.sampiyon;
			sampiyon = c.id();
			kaynakAd = e.getName().copy().append(Component.literal(" (")).append(Ceviri.sampiyonAdi(c)).append(")");
		} else if (e != null) {
			kaynakTur = e instanceof Yapi ? OlumOzetiPayload.KULE : e instanceof Minyon ? OlumOzetiPayload.MINYON
					: e instanceof EpikCanavar ? OlumOzetiPayload.EPIK : e instanceof OrmanCanavari ? OlumOzetiPayload.CANAVAR : OlumOzetiPayload.DIGER;
			kaynakAd = ad(e);
		} else {
			kaynakTur = OlumOzetiPayload.CEVRE;
			kaynakAd = Component.translatable("sampiyonlar.olum_ozeti.cevre");
		}
		// Yetenek hasarı: son kullanılan yetenek, yakın zamanda yoksa pasif
		if (yuva == YETENEK) {
			long[] son = id == null ? null : SON_YETENEK.get(id);
			yuva = son != null && simdi - son[1] <= YETENEK_PENCERE ? (int) son[0] : OlumOzetiPayload.PASIF;
		}
		// Satırın adı yeteneğin gerçek sahibinden: ödünçte Q/W/E ödünç şampiyonun, serbest yuva (R) ve gerisi asıl şampiyonun
		Champion y = c;
		if (c != null && e instanceof ServerPlayer sp && com.kuzencraft.sampiyonlar.champion.KitOdunc.aktif(sp)) {
			PlayerState ys = yuva >= 0 && yuva <= 3 ? AbilityManager.yuvaDurumu(sp, yuva) : AbilityManager.durum(sp);
			if (ys != null && ys.sampiyon != null) y = ys.sampiyon;
		}
		Component satirAd = switch (yuva) {
			case 0, 1, 2, 3 -> y != null ? Ceviri.yetenekAdi(y, yuva) : Component.translatable("sampiyonlar.olum_ozeti.yetenek");
			case OlumOzetiPayload.PASIF -> y != null && Ceviri.pasifAdi(y) != null ? Ceviri.pasifAdi(y)
					: Component.translatable("sampiyonlar.olum_ozeti.yetenek");
			case OlumOzetiPayload.OTOMATIK -> Component.translatable("sampiyonlar.olum_ozeti.otomatik");
			case OlumOzetiPayload.EK -> Component.translatable("sampiyonlar.olum_ozeti.ek");
			default -> kaynak == null ? Component.translatable("sampiyonlar.olum_ozeti.hasar")
					: Component.translatableWithFallback("sampiyonlar.olum_ozeti.hasar." + kaynak.getMsgId(),
							Component.translatable("sampiyonlar.olum_ozeti.hasar").getString());
		};
		ArrayDeque<Kayit> l = KAYITLAR.computeIfAbsent(hedef.getUUID(), u -> new ArrayDeque<>());
		while (!l.isEmpty() && (simdi - l.peekFirst().tick() > PENCERE || l.size() >= EN_COK_KAYIT)) l.pollFirst();
		l.addLast(new Kayit(simdi, id, kaynakTur, kaynakAd, sampiyon, c, yuva, satirAd, tur, miktar, kalkan));
	}

	/** Kaynağın adı: özel adı, modun birimiyse kendi çevirimiz (varlık türlerinin çeviri anahtarı yok), değilse vanilla adı. */
	private static Component ad(Entity e) {
		if (e.hasCustomName()) return e.getCustomName();
		var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
		if (com.kuzencraft.sampiyonlar.Sampiyonlar.MOD_ID.equals(id.getNamespace())) {
			return Component.translatableWithFallback("sampiyonlar.olum_ozeti.kaynak." + id.getPath(), id.getPath());
		}
		return e.getName();
	}

	// --- Özet ---

	/** Son {@link #PENCERE} tick'in özeti (kaynaklar ve satırlar gruplanmış, büyükten küçüğe). */
	public static OlumOzetiPayload ozet(ServerPlayer p) {
		ArrayDeque<Kayit> l = KAYITLAR.getOrDefault(p.getUUID(), new ArrayDeque<>());
		long simdi = tick(p);
		Map<String, List<Kayit>> gruplar = new LinkedHashMap<>();
		Kayit sonKayit = null;
		for (Kayit k : l) {
			if (simdi - k.tick() > PENCERE) continue;
			gruplar.computeIfAbsent(grupAnahtari(k), x -> new ArrayList<>()).add(k);
			sonKayit = k;
		}
		List<OlumOzetiPayload.Kaynak> kaynaklar = new ArrayList<>();
		for (List<Kayit> g : gruplar.values()) {
			Map<String, float[]> satirToplam = new LinkedHashMap<>();
			Map<String, Kayit> satirOrnek = new HashMap<>();
			for (Kayit k : g) {
				String a = k.yuva() + "/" + k.tur() + "/" + k.satirAd().getString();
				float[] t = satirToplam.computeIfAbsent(a, x -> new float[2]);
				t[0] += k.miktar();
				t[1] += k.kalkan();
				satirOrnek.putIfAbsent(a, k);
			}
			List<OlumOzetiPayload.Satir> satirlar = new ArrayList<>();
			for (Map.Entry<String, float[]> en : satirToplam.entrySet()) {
				Kayit k = satirOrnek.get(en.getKey());
				satirlar.add(new OlumOzetiPayload.Satir(k.satirAd(), k.yuva(), k.tur(), en.getValue()[0], en.getValue()[1]));
			}
			satirlar.sort((a, b) -> Float.compare(b.miktar(), a.miktar()));
			Kayit ilk = g.getFirst();
			boolean olduren = sonKayit != null && g.contains(sonKayit);
			long adet = g.stream().map(Kayit::kaynakId).distinct().count();
			Component ad = adet <= 1 ? ilk.kaynakAd()
					: ilk.kaynakTur() == OlumOzetiPayload.MINYON ? Component.translatable("sampiyonlar.olum_ozeti.minyonlar", String.valueOf(adet))
					: Component.translatable("sampiyonlar.olum_ozeti.coklu", ilk.kaynakAd(), String.valueOf(adet));
			kaynaklar.add(new OlumOzetiPayload.Kaynak(ad, ilk.kaynakTur(), ilk.sampiyon(), olduren, satirlar));
		}
		kaynaklar.sort((a, b) -> Float.compare(b.toplam(), a.toplam()));
		return new OlumOzetiPayload(kaynaklar);
	}

	/**
	 * Hangi kayıtlar tek kaynak satırında toplanır: şampiyonlar (ve kimliği olan diğer oyuncular) ayrı ayrı; şampiyon
	 * olmayan birimler türce birleşir (bütün minyonlar tek satır; kuleler, aynı ad taşıyan canavarlar kendi aralarında).
	 */
	private static String grupAnahtari(Kayit k) {
		if (k.kaynakId() == null) return "cevre";
		return switch (k.kaynakTur()) {
			case OlumOzetiPayload.MINYON -> "minyon";
			case OlumOzetiPayload.KULE, OlumOzetiPayload.CANAVAR, OlumOzetiPayload.EPIK -> "tur" + k.kaynakTur() + "/" + k.kaynakAd().getString();
			default -> k.kaynakId().toString();
		};
	}

	/** Maçta öldü (Mac.olumIzni): özeti yalnız ona gönder, tamponu boşalt. */
	public static void oldu(ServerPlayer p) {
		OlumOzetiPayload o = ozet(p);
		KAYITLAR.remove(p.getUUID());
		if (ServerPlayNetworking.canSend(p, OlumOzetiPayload.TYPE)) ServerPlayNetworking.send(p, o);
	}

	/** Testler ve maç sonu için. */
	public static void sifirla() {
		KAYITLAR.clear();
		SON_YETENEK.clear();
		baglam = 0;
	}

	static { MacDurumu.kaydet("OlumOzeti", OlumOzeti::sifirla); } // sıfırlama defteri: zaman tabanı sunucu tick'i: yeni sunucuda eski kayıtlar "taze" görünmesin
}
