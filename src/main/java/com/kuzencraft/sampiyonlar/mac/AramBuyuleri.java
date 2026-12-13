package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AtilmaEngeli;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Mermi;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * ARAM'a özel sihirdar büyüleri (Ar-Ge 26 aşama 4b; sayılar {@code lol/sihirdarBuyuleri.json → buyuler.kar_topu / berrak_zihin}).
 * {@code champion/SihirdarBuyuleri} yalnız bağlar: hangi büyünün hangi modda seçilebildiği ({@link #uygun}, json {@code modlar} /
 * {@code kapaliModlar}), Tuttur'un atılışı ({@link #karTopu}), ikinci basışta atılma ({@link #isaretli}, {@link #atil}) ve
 * Berrak Zihin ({@link #berrakZihin}).
 */
public final class AramBuyuleri {
	private AramBuyuleri() {}

	/** Tuttur işareti: atan → (işaretli birim, işaretin bittiği oyun tick'i). */
	private record Isaret(LivingEntity hedef, int bitis) {}

	private static final Map<UUID, Isaret> ISARETLER = new HashMap<>();

	/** Bu modda büyü seçilebilir mi? {@code modlar} varsa yalnız o modlarda; {@code kapaliModlar}'da değilse. */
	public static boolean uygun(JsonObject b, MacModu m) {
		if (b == null) return false;
		if (b.has("modlar") && !icinde(b, "modlar", m)) return false;
		return !(b.has("kapaliModlar") && icinde(b, "kapaliModlar", m));
	}

	private static boolean icinde(JsonObject b, String alan, MacModu m) {
		for (JsonElement e : b.getAsJsonArray(alan)) if (m.kimlik.equals(e.getAsString())) return true;
		return false;
	}

	/** Büyü seçiminin geçerli olduğu mod: maç (seçim dahil) sürüyorsa etkin mod, yoksa bir sonraki maçınki. */
	public static MacModu secimModu() {
		return Mac.asama() == Mac.Asama.BEKLEME ? MacModu.secili() : MacModu.etkin();
	}

	/**
	 * Seçili iki büyüden bu modda geçersiz olanı modun varsayılanıyla değiştirir (ARAM: Sıçrama + Tuttur, {@code aram.buyuler.varsayilan};
	 * klasik: {@code sihirdarBuyuleri.varsayilan}). İki yuva aynı büyü olmaz. Hepsi geçerliyse aynı dizi.
	 */
	public static String[] duzelt(String[] s, java.util.function.Function<String, JsonObject> buyu, String[] klasikVarsayilan) {
		MacModu m = secimModu();
		if (uygun(buyu.apply(s[0]), m) && uygun(buyu.apply(s[1]), m)) return s;
		String[] v = klasikVarsayilan;
		JsonObject a = LolVeri.aram();
		if (m == MacModu.ARAM && a.has("buyuler")) {
			var d = a.getAsJsonObject("buyuler").getAsJsonArray("varsayilan");
			v = new String[] {d.get(0).getAsString(), d.get(1).getAsString()};
		}
		String[] y = s.clone();
		for (int i = 0; i < 2; i++) {
			if (uygun(buyu.apply(y[i]), m)) continue;
			for (String aday : v) {
				if (!aday.equals(y[1 - i]) && uygun(buyu.apply(aday), m)) {
					y[i] = aday;
					break;
				}
			}
		}
		return y;
	}

	// --- Tuttur (Kar Topu) ---------------------------------------------------------------------------------------------------

	private static double hasar(ServerPlayer p, JsonObject b) {
		Statlar st = Hasar.statlar(p);
		int sv = st == null ? 1 : st.seviye;
		return b.get("hasarTaban").getAsDouble() + b.get("hasarSeviyeBasi").getAsDouble() * sv;
	}

	/** İlk basış: bakılan yöne kar topu; ilk düşmana gerçek hasar + işaret (görüş). Atış her zaman olur (bekleme başlar). */
	public static boolean karTopu(ServerPlayer p, JsonObject b) {
		ServerLevel level = p.level();
		double hiz = LolVeri.blok(b.get("mermiHizi").getAsDouble()) / 20;
		double menzil = LolVeri.blok(b.get("menzil").getAsDouble());
		double genislik = LolVeri.blok(b.get("mermiGenislik").getAsDouble());
		Vec3 bas = p.getEyePosition().subtract(0, 0.3, 0);
		Mermi.firlat(new Mermi(p, bas, p.getLookAngle(), hiz, menzil)
				.maksIsabet(1)
				.genislik(genislik)
				.filtre(e -> KitleKontrol.dusmanMi(p, e))
				.iz(k -> level.sendParticles(ParticleTypes.ITEM_SNOWBALL, k.x, k.y, k.z, 3, 0.08, 0.08, 0.08, 0))
				.isabet((t, m) -> isabet(p, b, t)));
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.8F, 0.9F);
		return true;
	}

	/** Kar topu isabeti (testler de çağırır): hasar, işaret ve takımına görüş. */
	public static void isabet(ServerPlayer p, JsonObject b, LivingEntity t) {
		Hasar.procHasar(p, t, hasar(p, b), Hasar.Tur.GERCEK);
		int bitis = Mac.oyunSuresi() + (int) Math.round(b.get("isaretSure").getAsDouble() * 20);
		ISARETLER.put(p.getUUID(), new Isaret(t, bitis));
		EkGorus.aciga(Takimlar.takimi(p), t, bitis); // LoL: işaretli hedef 3 sn görünür (Gerçek Görüş)
		if (p.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.SNOWFLAKE, t.getX(), t.getY(0.6), t.getZ(), 20, 0.3, 0.4, 0.3, 0.02);
		p.sendOverlayMessage(Component.translatable("sampiyonlar.aram.kar_topu_isabet"));
	}

	/** Tuttur'un işareti sürüyor mu (ikinci basış = atılma)? İşaretli ölmüş ya da süre geçmişse işaret silinir. */
	public static boolean isaretli(ServerPlayer p) {
		Isaret i = ISARETLER.get(p.getUUID());
		if (i == null) return false;
		if (!i.hedef.isAlive() || i.hedef.level() != p.level() || Mac.oyunSuresi() > i.bitis) {
			ISARETLER.remove(p.getUUID());
			return false;
		}
		return true;
	}

	/** Tuttur işaretinin sürdüğü birim ya da null (botun ikinci basış kararı, {@code BotAram}). */
	public static LivingEntity isaretliHedef(ServerPlayer p) {
		return isaretli(p) ? ISARETLER.get(p.getUUID()).hedef : null;
	}

	/**
	 * İkinci basış: işaretliye atıl (2500 hız), varınca aynı gerçek hasar. Köklü/yere bağlıyken olmaz (işaret kalır).
	 * @return atılma başladıysa true (çağıran Tuttur'un kalan beklemesini {@code iade} kadar azaltır)
	 */
	public static boolean atil(ServerPlayer p, JsonObject b) {
		Isaret i = ISARETLER.get(p.getUUID());
		if (i == null) return false;
		String engel = AtilmaEngeli.hareketEngeli(p);
		if (engel != null) {
			p.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek." + engel, com.kuzencraft.sampiyonlar.Ceviri.buyuAdi("kar_topu")));
			return false;
		}
		LivingEntity t = i.hedef;
		double hiz = LolVeri.blok(b.get("atilmaHizi").getAsDouble()) / 20;
		int maks = (int) Math.ceil(p.distanceTo(t) / hiz) + 40;
		boolean basladi = Hareket.atil(p, t, hiz, maks, varilan -> {
			if (t.isAlive()) Hasar.procHasar(p, t, hasar(p, b), Hasar.Tur.GERCEK);
		}, k -> p.level().sendParticles(ParticleTypes.SNOWFLAKE, k.x, k.y + 0.8, k.z, 2, 0.2, 0.3, 0.2, 0));
		if (basladi) ISARETLER.remove(p.getUUID());
		return basladi;
	}

	// --- Berrak Zihin (Clarity) ----------------------------------------------------------------------------------------------

	/** Kendine en yüksek mananın {@code kendiOran}'ı, {@code menzil}deki dost şampiyonlara kendi en yükseklerinin {@code dostOran}'ı. */
	public static boolean berrakZihin(ServerPlayer p, JsonObject b) {
		double r = LolVeri.blok(b.get("menzil").getAsDouble());
		manaVer(p, b.get("kendiOran").getAsDouble());
		for (ServerPlayer d : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(r, 4, r),
				d -> d != p && d.isAlive() && !d.isSpectator() && KitleKontrol.dostMu(p, d) && d.distanceTo(p) <= r)) {
			manaVer(d, b.get("dostOran").getAsDouble());
		}
		p.level().sendParticles(ParticleTypes.ENCHANT, p.getX(), p.getY() + 1, p.getZ(), 40, r / 3, 0.5, r / 3, 0.5);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
		return true;
	}

	private static void manaVer(ServerPlayer p, double oran) {
		Statlar st = Hasar.statlar(p);
		if (st == null || st.veri.kaynak != LolVeri.Kaynak.MANA) return; // enerji/manasız şampiyona işlemez
		st.mana = Math.min(st.maxMana(), st.mana + st.maxMana() * oran);
	}

	static {
		MacDurumu.kaydet("AramBuyuleri", ISARETLER::clear);
	}
}
