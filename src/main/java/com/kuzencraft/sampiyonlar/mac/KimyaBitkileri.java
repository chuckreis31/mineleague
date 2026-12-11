package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Kimya bölgesinin bitkileri (LoL wiki Elemental Rift → Chemtech Rift; Honeyfruit, Scryer's Bloom). Bitki, Minecraft'ta
 * bir çiçek bloğudur: vurmak (sol tık) ya da sağ tıklamak bitkiyi "patlatır".
 * <ul>
 *   <li><b>Bal meyvesi</b> (8; iki üssün kurt ve mavi kampı yanında, yırtıcıların nehir girişlerinde): patlayınca yere 5
 *       meyve düşer (30 sn). Üstünden geçen şampiyon yer: en yüksek mananın %6'sı ve en yüksek canın %3.5'i ile
 *       14→116'nın büyüğü kadar iyileşir; Kimya mutasyonu yavaşlatmayı kaldırır, aynı miktarda kalkan verir (kalkanlar
 *       üst üste biner, saniyede toplamın %5'i söner).</li>
 *   <li><b>Görüş çiçeği</b> (14; üs kapılarının önü, kurt ve kızıl kamplar, üst/alt iç kuleler, nehre bakan çalılar):
 *       patlatanın baktığı yöne büyük bir koni polen salar: koniye giren rakip şampiyonlar 3 sn, şampiyon dışı rakip
 *       birimler 12 sn açığa çıkar, totemlerin canı 1'e düşer; konideki dost şampiyonlar 4.5 sn boyunca koninin yönüne
 *       bakarken %40 hızlanır.</li>
 * </ul>
 * Yeniden büyüme: bal meyvesi 5.5-7 dk, çiçek 5-6.5 dk (tomurcuk 60 sn dahil). Değerler {@code epik.bolge.kimya}.
 * TAHMİN: konumlar, kalkan miktarı (iyileşmeyle aynı), koni boyu/açısı, meyve toplama yarıçapı.
 */
public final class KimyaBitkileri {
	private KimyaBitkileri() {}

	public enum Tur { MEYVE, CICEK }

	/** Haritadaki bir bitki: yeri, türü, yeniden büyüyeceği tick (-1 = olgun). */
	public static final class Bitki {
		public final Tur tur;
		public final BlockPos yer;
		int buyume = -1;

		Bitki(Tur tur, BlockPos yer) {
			this.tur = tur;
			this.yer = yer;
		}

		public boolean olgun() {
			return buyume < 0;
		}
	}

	/** Yerdeki meyve: konum, bitiş. */
	public record Meyve(Vec3 yer, int bitis) {}

	/** Çiçek poleni: dost şampiyon → (koninin yönü, bitiş). */
	private record Polen(Vec3 yon, int bitis) {}

	private static final List<Bitki> BITKILER = new ArrayList<>();
	private static final List<Meyve> MEYVELER = new ArrayList<>();
	private static final Map<UUID, Polen> POLEN = new HashMap<>();
	private static boolean kayitli;
	private static ServerLevel level;
	private static final DustParticleOptions BAL = new DustParticleOptions(0xFFB040, 1.3F);
	private static final DustParticleOptions SARI = new DustParticleOptions(0xE8F060, 1.2F);

	private static JsonObject veri() {
		return LolVeri.epik().getAsJsonObject("bolge").getAsJsonObject("kimya");
	}

	public static List<Bitki> bitkiler() {
		return Collections.unmodifiableList(BITKILER);
	}

	public static List<Meyve> meyveler() {
		return Collections.unmodifiableList(MEYVELER);
	}

	static void sifirla() {
		BITKILER.clear();
		MEYVELER.clear();
		POLEN.clear();
		level = null;
	}

	/** Bitkiye vurma / sağ tıklama: iki olay bir kez kaydedilir. */
	private static void kaydet() {
		if (kayitli) return;
		kayitli = true;
		AttackBlockCallback.EVENT.register((oyuncu, lv, el, pos, yon) -> {
			if (oyuncu instanceof ServerPlayer p && tetikle(p, pos)) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
		UseBlockCallback.EVENT.register((oyuncu, lv, el, isabet) -> {
			if (oyuncu instanceof ServerPlayer p && tetikle(p, isabet.getBlockPos())) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		});
	}

	// --- Kurulum ---------------------------------------------------------------------------------------------

	/** Harita Kimya bölgesine döndü: bitkileri yerleştir. */
	static void kur(MinecraftServer server, ServerLevel l, VadiNoktalari n, Vec3 orta) {
		kaydet();
		sifirla();
		level = l;
		for (Orman.Kamp k : Orman.kamplar()) {
			Vec3 m = k.merkez, nehre = EjderBolgesi.yatay(orta.subtract(m)), yan = new Vec3(-nehre.z, 0, nehre.x);
			switch (k.tur) {
				case "kurtlar" -> {
					ekle(Tur.MEYVE, m.add(yan.scale(5)), m.y);
					ekle(Tur.CICEK, m.add(yan.scale(-5)), m.y);
					ekle(Tur.CICEK, m.add(nehre.scale(9)), m.y); // nehre bakan çalı
				}
				case "mavi_bekci" -> ekle(Tur.MEYVE, m.add(yan.scale(-5)), m.y);
				case "kizil_diken" -> ekle(Tur.CICEK, m.add(yan.scale(5)), m.y);
				case "yirticilar" -> {
					ekle(Tur.MEYVE, m.add(nehre.scale(8)).add(yan.scale(3)), m.y);
					ekle(Tur.MEYVE, m.add(nehre.scale(8)).add(yan.scale(-3)), m.y);
				}
				case "kayalar" -> ekle(Tur.CICEK, m.add(nehre.scale(9)), m.y); // nehre bakan çalı
				default -> {}
			}
		}
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			VadiNoktalari.Us us = n.us(t);
			if (us != null) ekle(Tur.CICEK, us.konum().add(EjderBolgesi.yatay(orta.subtract(us.konum())).scale(LolVeri.blok(1200))), us.y);
		}
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y.tur() == VadiYapisi.Tur.IC && ("ust".equals(y.koridor) || "alt".equals(y.koridor))) {
				Vec3 d = EjderBolgesi.yatay(orta.subtract(y.position()));
				ekle(Tur.CICEK, y.position().add(d.scale(6)), y.getY());
			}
		}
	}

	private static void ekle(Tur tur, Vec3 yer, double refY) {
		double y = VadiNoktalari.guvenliY(level, yer.x, refY - 4, yer.z);
		if (Math.abs(y - refY) > 4) y = VadiNoktalari.guvenliY(level, yer.x, refY + 2, yer.z);
		BlockPos p = BlockPos.containing(yer.x, y, yer.z);
		Bitki b = new Bitki(tur, p);
		BITKILER.add(b);
		dik(b);
	}

	private static void dik(Bitki b) {
		EjderBolgesi.koy(b.yer, (b.tur == Tur.MEYVE ? Blocks.TORCHFLOWER : Blocks.BLUE_ORCHID).defaultBlockState());
	}

	// --- Tetikleme -------------------------------------------------------------------------------------------

	/** Oyuncu bu bloğa vurdu / tıkladı: olgun bir bitkiyse patlar. */
	static boolean tetikle(ServerPlayer p, BlockPos pos) {
		if (level == null || p.level() != level) return false;
		for (Bitki b : BITKILER) {
			if (b.yer.equals(pos)) {
				// Menzil: Fabric'in saldırı olayı sunucunun uzaklık denetiminden önce gelir; uzaktan (hileli istemci) patlamasın
				if (b.olgun() && Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isSpectator() && p.isWithinBlockInteractionRange(pos, 1.0)) patlat(p, b);
				return true;
			}
		}
		return false;
	}

	/** Testler için de: oyuncu bitkiyi patlatır. */
	public static void patlat(ServerPlayer p, Bitki b) {
		if (!b.olgun()) return;
		JsonObject v = veri();
		int simdi = Mac.oyunSuresi();
		JsonObject t = v.getAsJsonObject(b.tur == Tur.MEYVE ? "meyve" : "cicek");
		var yb = t.getAsJsonArray("yeniden");
		double sn = yb.get(0).getAsDouble() + level.getRandom().nextDouble() * (yb.get(1).getAsDouble() - yb.get(0).getAsDouble());
		b.buyume = simdi + (int) Math.round(sn * 20);
		EjderBolgesi.koy(b.yer, Blocks.AIR.defaultBlockState());
		Vec3 m = Vec3.atBottomCenterOf(b.yer);
		if (b.tur == Tur.MEYVE) {
			// 5 meyve, patlatanın ötesine yayılır
			for (Vec3 y : meyveDagit(level, p, m)) MEYVELER.add(new Meyve(y, simdi + (int) Math.round(t.get("sure").getAsDouble() * 20)));
		} else {
			cicek(p, m, t, simdi);
		}
	}

	/** Görüş çiçeği: patlatanın baktığı yöne koni. */
	private static void cicek(ServerPlayer p, Vec3 m, JsonObject t, int simdi) {
		cicekEfekti(level, p, m, t, simdi, true);
	}

	/**
	 * Ortak keşif/görüş çiçeği koni efekti ({@link KimyaBitkileri} ve {@link VadiBitkileri} kullanır).
	 * @param hizVer true ise konideki dost şampiyonlar da polen yönünde hızlanır (Kimya bölgesi).
	 */
	public static void cicekEfekti(ServerLevel lv, ServerPlayer p, Vec3 m, JsonObject t, int simdi, boolean hizVer) {
		String takim = Takimlar.takimi(p);
		Vec3 yon = EjderBolgesi.yatay(p.getLookAngle());
		double boy = LolVeri.blok(t.get("koniBoy").getAsDouble()), yari = Math.toRadians(t.get("koniAci").getAsDouble()) / 2;
		for (int i = 1; i <= 16; i++) {
			for (double a : new double[] {-yari, 0, yari}) {
				Vec3 d = new Vec3(yon.x * Math.cos(a) - yon.z * Math.sin(a), 0, yon.x * Math.sin(a) + yon.z * Math.cos(a));
				Vec3 n = m.add(d.scale(boy * i / 16));
				lv.sendParticles(SARI, n.x, n.y + 0.8, n.z, 2, 0.4, 0.3, 0.4, 0);
			}
		}
		lv.playSound(null, m.x, m.y, m.z, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 1.2F, 1.4F);
		int sampiyonSure = (int) Math.round(t.get("sampiyonAciga").getAsDouble() * 20), digerSure = (int) Math.round(t.get("digerAciga").getAsDouble() * 20);
		JsonObject kimyaCicek = veri().getAsJsonObject("cicek");
		int hizSure = (int) Math.round((t.has("hizSure") ? t : kimyaCicek).get("hizSure").getAsDouble() * 20);
		var kutu = new net.minecraft.world.phys.AABB(m, m).inflate(boy, 8, boy);
		for (LivingEntity e : lv.getEntitiesOfClass(LivingEntity.class, kutu, x -> x.isAlive() && x.getTeam() != null)) {
			if (!konide(m, yon, boy, yari, e.position())) continue;
			boolean sampiyon = e instanceof ServerPlayer || e instanceof Kukla;
			if (takim != null && takim.equals(e.getTeam().getName())) {
				if (hizVer && e instanceof ServerPlayer d) POLEN.put(d.getUUID(), new Polen(yon, simdi + hizSure));
				continue;
			}
			EkGorus.aciga(takim, e, simdi + (sampiyon ? sampiyonSure : digerSure));
			if (e instanceof Totem w && w.getHealth() > 1) w.setHealth(1);
		}
	}

	static boolean konide(Vec3 m, Vec3 yon, double boy, double yari, Vec3 p) {
		Vec3 d = new Vec3(p.x - m.x, 0, p.z - m.z);
		double l = d.length();
		if (l > boy) return false;
		if (l < 2.5) return true; // bitkinin dibindekiler (patlatan dahil) polene değer
		return Math.acos(Math.max(-1, Math.min(1, d.scale(1 / l).dot(yon)))) <= yari;
	}

	// --- Tick ------------------------------------------------------------------------------------------------

	static void tick(MinecraftServer server, ServerLevel l, int simdi) {
		if (level == null) return;
		JsonObject v = veri();
		for (Bitki b : BITKILER) {
			if (!b.olgun() && simdi >= b.buyume) {
				b.buyume = -1;
				dik(b);
			}
			if (b.olgun() && simdi % 20 == 0) {
				Vec3 m = Vec3.atBottomCenterOf(b.yer);
				l.sendParticles(b.tur == Tur.MEYVE ? BAL : SARI, m.x, m.y + 0.6, m.z, 2, 0.2, 0.2, 0.2, 0);
			}
		}
		// Meyveler
		MEYVELER.removeIf(f -> f.bitis() <= simdi);
		double r = LolVeri.blok(v.getAsJsonObject("meyve").get("toplama").getAsDouble());
		for (var it = MEYVELER.iterator(); it.hasNext();) {
			Meyve f = it.next();
			if (simdi % 5 == 0) l.sendParticles(BAL, f.yer().x, f.yer().y + 0.25, f.yer().z, 2, 0.08, 0.08, 0.08, 0);
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (Mac.oluMu(p) || p.position().distanceTo(f.yer()) > r) continue;
				ye(p);
				it.remove();
				break;
			}
		}
		// Polen hızı: koninin yönüne bakan dostlar
		if (simdi % 5 == 0 && !POLEN.isEmpty()) {
			JsonObject c = v.getAsJsonObject("cicek");
			POLEN.values().removeIf(p -> p.bitis() <= simdi);
			for (var en : POLEN.entrySet()) {
				ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
				Statlar st = p == null ? null : Hasar.statlar(p);
				if (st == null || Mac.oluMu(p)) continue;
				double aci = Math.acos(Math.max(-1, Math.min(1, EjderBolgesi.yatay(p.getLookAngle()).dot(en.getValue().yon()))));
				if (aci <= Math.toRadians(c.get("koniAci").getAsDouble()) / 2) {
					st.geciciEkle("hareket", "gorus_cicegi", c.get("hiz").getAsDouble(), 6, p.level().getGameTime());
				}
			}
		}
	}

	/**
	 * Bal meyvesi patladı: meyveler patlatanın ötesine yelpaze gibi yayılır (yerdeki konumlar). Ses de burada.
	 * {@link VadiBitkileri}'nin nehirdeki bal meyvesi de kullanır.
	 */
	static List<Vec3> meyveDagit(ServerLevel level, ServerPlayer p, Vec3 m) {
		JsonObject t = veri().getAsJsonObject("meyve");
		Vec3 ileri = EjderBolgesi.yatay(m.subtract(p.position()));
		int adet = t.get("adet").getAsInt();
		List<Vec3> yerler = new ArrayList<>();
		for (int i = 0; i < adet; i++) {
			double a = Math.toRadians(-70 + 140.0 * i / Math.max(1, adet - 1));
			Vec3 d = new Vec3(ileri.x * Math.cos(a) - ileri.z * Math.sin(a), 0, ileri.x * Math.sin(a) + ileri.z * Math.cos(a));
			Vec3 y = m.add(d.scale(2.5 + level.getRandom().nextDouble() * 0.5));
			yerler.add(new Vec3(y.x, VadiNoktalari.guvenliY(level, y.x, m.y - 3, y.z), y.z));
		}
		level.playSound(null, m.x, m.y, m.z, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, 1.0F);
		return yerler;
	}

	/** Meyve yendi (Kimya bölgesi): iyileşme + mana + kalkan. */
	public static void ye(ServerPlayer p) {
		ye(p, true);
	}

	/**
	 * Meyve yendi: iyileşme + mana. Kimya mutasyonu aynı miktarda sönen kalkan (saniyede toplamın %5'i); mutasyonsuz bal
	 * meyvesi ({@link VadiBitkileri}) bunun yerine kısa süre yavaşlatır.
	 */
	public static void ye(ServerPlayer p, boolean kimya) {
		JsonObject m = veri().getAsJsonObject("meyve");
		Statlar st = Hasar.statlar(p);
		int sv = st == null ? 1 : st.seviye;
		var duz = m.getAsJsonArray("iyilesme");
		double azami = Hasar.lolOlcekli(p) ? p.getMaxHealth() : p.getMaxHealth() * Hasar.VANILLA_OLCEK;
		double iyi = Math.max(azami * m.get("canYuzde").getAsDouble(), LolVeri.seviyeArasi(duz.get(0).getAsDouble(), duz.get(1).getAsDouble(), sv));
		Destek.iyilestir(p, (float) iyi);
		if (st != null && st.maxMana() > 0) st.mana = Math.min(st.maxMana(), st.mana + st.maxMana() * m.get("manaYuzde").getAsDouble());
		if (kimya) {
			double kalkan = iyi * m.get("kalkanOrani").getAsDouble();
			int sure = (int) Math.round(20 / m.get("kalkanSonme").getAsDouble());
			Destek.sonenKalkan(p, (float) kalkan, sure, "bal_meyvesi_" + p.level().getGameTime());
		} else {
			JsonObject b = LolVeri.orman().getAsJsonObject("bitkiler").getAsJsonObject("balMeyvesi");
			com.kuzencraft.sampiyonlar.champion.KitleKontrol.yavaslat(p, Math.max(1, (int) Math.round(b.get("yavaslatmaSure").getAsDouble() * 20)),
					b.get("yavaslatma").getAsDouble());
		}
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.8F, 1.2F);
		if (p.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1, p.getZ(), 6, 0.3, 0.4, 0.3, 0);
	}
}
