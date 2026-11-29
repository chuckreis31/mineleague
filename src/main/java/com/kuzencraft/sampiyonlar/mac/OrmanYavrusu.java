package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * Orman yavruları (LoL jungle companions, V26.16): Rüzgâr Yavrusu, Yosun Fidanı, Kor Yavrusu.
 * <ul>
 *   <li>Büyük canavar öldürünce 1 ödül; saklanan bonus ödül (60 sn'de bir) +1 ödül ve 20 altın. 15 ödülde Serbest Çarpma
 *       (1000, şampiyona 40 + yavaşlatma), 35'te İlkel Çarpma (1400, çevredeki canavarlara da) ve yavrunun son pasifi.</li>
 *   <li>Yavru, sana saldıran canavarlara saniyede bir gerçek hasar vurur ve seni iyileştirir.</li>
 *   <li>Epik olmayan canavarlara %10 fazla hasar (gerçek hasar hariç), onlardan %50 az hasar.</li>
 *   <li>Büyük canavar öldürünce iyileşme, mana ve 80 TP (ilkinde +150).</li>
 *   <li>Canavar Avcısı: minyon altının canavar altınının %40'ını geçerse 14:00'e kadar minyonlar 13 az altın ve %50 az TP verir.</li>
 *   <li>Satılamaz (V25.09). Son evrimde eşya envanterden tüketilir, yuvası boşalır; etkileri (İlkel Çarpma, son pasif) ve
 *       "tek yavru" sınırı sürer (wiki: "The item's effects and item group limitations persist through the item's
 *       consumption"): tür {@link Durum#tuketilen}'de saklanır, {@link #yavru} ona da bakar.</li>
 * </ul>
 * Sayılar: lol_degerleri.json → orman.yavru.
 */
public final class OrmanYavrusu {
	private OrmanYavrusu() {}

	static final class Durum {
		int odul;
		int bonus;
		int sonrakiBonus = Integer.MIN_VALUE;
		boolean ilkBuyuk = true;
		double minyonAltin, canavarAltin;
		int sonHasarAlma;
		int korYuk;
		/** Rüzgâr: öldürme hızının kalan tick'i ve öldürmenin çalıda olup olmadığı. */
		int ruzgarKalan;
		boolean caliOldurme;
		boolean calidaydi;
		int caliKalan;
		/** Son evrimde tüketilen yavrunun türü (eşya yuvada değil ama etkileri sürer) ya da null. */
		String tuketilen;
	}

	private record Yanik(LivingEntity hedef, ServerPlayer yakan, int[] kalan, double saniyelik) {}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();
	private static final List<Yanik> YANIKLAR = new ArrayList<>();

	public static JsonObject veri() {
		return LolVeri.orman().getAsJsonObject("yavru");
	}

	private static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
		YANIKLAR.clear();
	}

	/** Oyuncunun orman yavrusu türü (ruzgar, yosun, kor) ya da null: yuvadaki eşya ya da son evrimde tüketilmiş yavru. */
	public static String yavru(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return null;
		int yuva = yavruYuvasi(s);
		if (yuva >= 0) return LolVeri.esya(s.esyalar.get(yuva)).get("yavru").getAsString();
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null ? null : d.tuketilen;
	}

	/** Yavru eşyasının yuvası ya da -1. */
	private static int yavruYuvasi(Mac.Istatistik s) {
		for (int i = 0; i < s.esyalar.size(); i++) {
			String id = s.esyalar.get(i);
			JsonObject e = id.isEmpty() ? null : LolVeri.esya(id);
			if (e != null && e.has("yavru")) return i;
		}
		return -1;
	}

	/** Yavru son evrimde tüketildi mi (eşya yuvada yok, etkileri sürüyor)? */
	public static boolean tuketildi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.tuketilen != null;
	}

	/**
	 * LoL: yavru son evrime ulaşınca eşya envanterden tüketilir (yuva boşalır), etkileri ve tek yavru sınırı sürer.
	 * Dükkân geçmişi silinir: geri alma tüketilmiş eşyayı iade etmesin.
	 */
	private static void tuket(ServerPlayer p, Durum d, String tur) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		d.tuketilen = tur;
		int yuva = yavruYuvasi(s);
		if (yuva < 0) return;
		s.esyalar.set(yuva, "");
		s.adetler[yuva] = 0;
		Dukkan.gecmisiSil(p);
		Dukkan.statlariUygula(p);
		Dukkan.gonder(p);
		p.sendSystemMessage(Component.translatable("sampiyonlar.orman.yavru_tuketildi").withStyle(ChatFormatting.GREEN));
	}

	/** 0: yavru yok ya da evrimsiz, 1: Serbest Çarpma, 2: İlkel Çarpma + son pasif. */
	public static int evrim(ServerPlayer p) {
		if (yavru(p) == null) return 0;
		JsonArray e = veri().getAsJsonArray("evrim");
		int o = durum(p).odul;
		return o >= e.get(1).getAsInt() ? 2 : o >= e.get(0).getAsInt() ? 1 : 0;
	}

	/** Son evrimin (eşyanın tüketildiği) ödül eşiği: 35. */
	public static int sonEvrimOdulu() {
		return veri().getAsJsonArray("evrim").get(1).getAsInt();
	}

	/** Ödül sayısı (HUD ve testler). */
	public static int odul(ServerPlayer p) {
		return durum(p).odul;
	}

	/** Testler için. */
	public static void odulAyarla(ServerPlayer p, int odul) {
		durum(p).odul = odul;
	}

	public static int korYuku(ServerPlayer p) {
		return durum(p).korYuk;
	}

	/** Seviye 1 → 18 doğrusal aralık. */
	private static double aralik(JsonArray a, double seviye) {
		double t = Math.max(0, Math.min(1, (seviye - 1) / 17.0));
		return a.get(0).getAsDouble() + (a.get(1).getAsDouble() - a.get(0).getAsDouble()) * t;
	}

	private static int seviye(ServerPlayer p) {
		Statlar st = Hasar.statlar(p);
		return st == null ? 1 : st.seviye;
	}

	private static double ortalamaSeviye(MinecraftServer server) {
		double t = 0;
		int n = 0;
		for (ServerPlayer o : Mac.katilimcilar(server)) {
			Statlar st = Hasar.statlar(o);
			if (st == null) continue;
			t += st.seviye;
			n++;
		}
		return n == 0 ? 1 : t / n;
	}

	// --- Çarpma -----------------------------------------------------------------------------------------------

	/** Çarpmanın canavara/minyona hasarı: 600 / 1000 / 1400. */
	public static double carpmaHasari(ServerPlayer p) {
		return veri().getAsJsonArray("carpma").get(evrim(p)).getAsDouble();
	}

	/** Çarpma şampiyonlara vurabilir mi? (Serbest Çarpma ve sonrası) */
	public static boolean carpmaSampiyona(ServerPlayer p) {
		return evrim(p) >= 1;
	}

	/** Serbest/İlkel Çarpma şampiyona: 40 gerçek hasar ve 2 sn %20 yavaşlatma. */
	public static void carpmaSampiyonVur(ServerPlayer p, LivingEntity t) {
		JsonObject v = veri();
		Hasar.procHasar(p, t, v.get("sampiyonaHasar").getAsDouble(), Hasar.Tur.GERCEK);
		KitleKontrol.yavaslat(t, (int) Math.round(v.get("sampiyonYavasSure").getAsDouble() * 20), v.get("sampiyonYavaslatma").getAsDouble());
	}

	/** İlkel Çarpma: hedefin çevresindeki diğer canavarlara da aynı hasar. */
	public static void ilkelCarpma(ServerPlayer p, LivingEntity hedef, double hasar) {
		if (evrim(p) < 2) return;
		double r = LolVeri.blok(veri().get("ilkelYaricap").getAsDouble());
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, hedef.getBoundingBox().inflate(r, 3, r),
				x -> x != hedef && x.isAlive() && canavarMi(x))) {
			Hasar.procHasar(p, e, hasar, Hasar.Tur.GERCEK);
		}
	}

	public static boolean canavarMi(LivingEntity e) {
		return e instanceof OrmanCanavari || e instanceof EpikCanavar;
	}

	// --- Hasar hattı -------------------------------------------------------------------------------------------

	/** Yavrulu oyuncunun epik olmayan canavarlara giden gerçek olmayan hasarı %10 fazla. */
	public static double cikisCarpani(ServerPlayer kaynak, LivingEntity hedef, Hasar.Tur tur) {
		if (tur == Hasar.Tur.GERCEK || !(hedef instanceof OrmanCanavari) || yavru(kaynak) == null) return 1;
		return 1 + veri().get("canavaraHasar").getAsDouble();
	}

	/** Epik olmayan canavardan yavrulu oyuncuya gelen hasar %50. */
	public static double girisCarpani(LivingEntity kaynak, LivingEntity hedef) {
		if (!(kaynak instanceof OrmanCanavari) || !(hedef instanceof ServerPlayer p) || yavru(p) == null) return 1;
		return veri().get("canavardanHasar").getAsDouble();
	}

	/** Herhangi bir hasar alındı (Yosun Fidanı'nın 10 sn sayacı). */
	public static void hasarAldi(LivingEntity hedef) {
		if (hedef instanceof ServerPlayer p && DURUMLAR.containsKey(p.getUUID())) durum(p).sonHasarAlma = Mac.oyunSuresi();
	}

	/** Oyuncu düşman şampiyona (yetenek ya da normal vuruşla) hasar verdi: Kor Yavrusu'nun 100 yükü patlar. */
	public static void hasarVerdi(ServerPlayer p, LivingEntity hedef, boolean proc) {
		if (proc || !(hedef instanceof ServerPlayer h) || h == p || !KitleKontrol.dusmanMi(p, h)) return;
		if (!"kor".equals(yavru(p)) || evrim(p) < 2) return;
		Durum d = durum(p);
		JsonObject k = veri().getAsJsonObject("kor");
		if (d.korYuk < k.get("enFazla").getAsInt()) return;
		d.korYuk = 0;
		double r = LolVeri.blok(k.get("yaricap").getAsDouble());
		int sure = (int) Math.round(k.get("sure").getAsDouble() * 20);
		List<LivingEntity> l = new ArrayList<>(KitleKontrol.alandakiDusmanlar(p, hedef.position(), r, 3));
		if (!l.contains(hedef)) l.add(hedef);
		for (LivingEntity e : l) {
			if (!(e instanceof ServerPlayer)) continue; // LoL: yanma şampiyonlara (en yüksek canın yüzdesi)
			double saniyelik = e.getMaxHealth() * k.get("yuzde").getAsDouble() / k.get("sure").getAsDouble();
			YANIKLAR.add(new Yanik(e, p, new int[] {sure}, saniyelik));
			KitleKontrol.yavaslat(e, (int) Math.round(k.get("yavasSure").getAsDouble() * 20), k.get("yavaslatma").getAsDouble());
		}
		p.level().playSound(null, hedef.getX(), hedef.getY(), hedef.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
	}

	// --- Ödüller ---------------------------------------------------------------------------------------------

	/** Orman canavarı öldü (Orman.oldu / Yengecler.oldu). @param buyuk büyük canavar mı @param kampBitti kamp temizlendi mi */
	static void canavarOldu(ServerPlayer p, String tur, double altin, boolean buyuk, boolean kampBitti) {
		String y = yavru(p);
		Durum d = durum(p);
		d.canavarAltin += altin;
		if (y == null) return;
		JsonObject v = veri();
		MinecraftServer server = p.level().getServer();
		if (buyuk) {
			int once = evrim(p);
			d.odul++;
			int harca = once >= 2 ? 2 : 1;
			if (d.bonus >= harca) {
				d.bonus -= harca;
				d.odul++;
				Dukkan.altinVer(p, v.get("bonusAltin").getAsInt());
			}
			int sonra = evrim(p);
			if (sonra > once) evrimDuyur(p, sonra);
			else if (sonra < 2) {
				int hedef = v.getAsJsonArray("evrim").get(sonra).getAsInt();
				p.sendOverlayMessage(Component.translatable("sampiyonlar.orman.yavru_odul", d.odul, hedef).withStyle(ChatFormatting.GREEN));
			}
			// İyileşme ve mana: eksik can/mananın %1'i başına %1,25, en yüksek değere kadar (ortalama seviyeye göre)
			double sv = ortalamaSeviye(server);
			double eksikCan = 1 - p.getHealth() / Math.max(1, p.getMaxHealth());
			Destek.iyilestir(p, (float) (aralik(v.getAsJsonArray("iyilesme"), sv) * Math.min(1, eksikCan * v.get("eksikCarpani").getAsDouble())));
			Statlar st = Hasar.statlar(p);
			if (st != null && st.maxMana() > 0) {
				double eksikMana = 1 - st.mana / st.maxMana();
				st.mana = Math.min(st.maxMana(), st.mana + aralik(v.getAsJsonArray("mana"), sv) * Math.min(1, eksikMana * v.get("eksikCarpani").getAsDouble()));
			}
			// TP: her büyük canavarda 80, ilkinde +150; ortalamanın 1,1 seviye gerisindeysen tam seviye farkı başına +50
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) {
				double tp = v.get("tp").getAsDouble() + (d.ilkBuyuk ? v.get("ilkTp").getAsDouble() : 0);
				double geri = sv - ps.statlar.seviye;
				if (geri > 1.1) tp += 50 * Math.floor(geri);
				StatMotoru.tpVer(p, ps.statlar, (int) Math.round(tp));
			}
			d.ilkBuyuk = false;
			if (sonra >= 2) {
				if ("kor".equals(y)) d.korYuk = v.getAsJsonObject("kor").get("enFazla").getAsInt();
				if ("ruzgar".equals(y)) {
					d.ruzgarKalan = (int) Math.round(v.getAsJsonObject("ruzgar").get("azalma").getAsDouble() * 20);
					d.caliOldurme = cali(p);
				}
			}
		}
		if (kampBitti && "yosun".equals(y) && evrim(p) >= 2) yosunKalkani(p);
	}

	private static void evrimDuyur(ServerPlayer p, int evrim) {
		p.sendSystemMessage(Component.translatable(evrim == 1 ? "sampiyonlar.orman.yavru_evrim1" : "sampiyonlar.orman.yavru_evrim2").withStyle(ChatFormatting.GREEN));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	/** Minyon öldü: Canavar Avcısı cezası (14:00'e kadar, minyon altını canavar altınının %40'ını geçtiyse). @return altın düşüşü */
	public static int minyonAltini(ServerPlayer p, int altin) {
		if (yavru(p) == null) return altin;
		Durum d = durum(p);
		JsonObject v = veri();
		int sonuc = altin;
		if (cezali(p)) sonuc = Math.max(0, altin - v.get("avciAltin").getAsInt());
		d.minyonAltin += sonuc;
		return sonuc;
	}

	/**
	 * Minyon TP çarpanı: orman eşyası koridor minyonu TP'sini dakikaya göre %70 → 0 azaltır (20. dakikada biter; oyunun
	 * ortalama seviyesinden 1,5 seviye gerideyse yok), Canavar Avcısı ayrıca %50 azaltır.
	 */
	public static double minyonTpCarpani(ServerPlayer p) {
		if (yavru(p) == null) return 1;
		double c = 1 - minyonTpAzaltmasi(p);
		return cezali(p) ? c * (1 - veri().get("avciTp").getAsDouble()) : c;
	}

	/** Orman eşyasının koridor minyonu TP azaltması (0-1): {@code minyonTpAzaltma} × (1 − dakika / {@code minyonTpSon}). */
	public static double minyonTpAzaltmasi(ServerPlayer p) {
		if (yavru(p) == null) return 0;
		JsonObject v = veri();
		double son = v.get("minyonTpSon").getAsDouble();
		int dakika = Mac.oyunSuresi() / 1200; // "dakikaya göre": tam dakika
		if (dakika >= son) return 0;
		Statlar st = Hasar.statlar(p);
		MinecraftServer server = p.level().getServer();
		if (st != null && server != null) {
			int toplam = 0, n = 0;
			for (ServerPlayer o : Mac.katilimcilar(server)) {
				Statlar os = Hasar.statlar(o);
				if (os == null) continue;
				toplam += os.seviye;
				n++;
			}
			if (n > 0 && (double) toplam / n - st.seviye >= v.get("minyonTpGeride").getAsDouble()) return 0;
		}
		return v.get("minyonTpAzaltma").getAsDouble() * (1 - dakika / son);
	}

	private static boolean cezali(ServerPlayer p) {
		if (yavru(p) == null || Mac.oyunSuresi() / 20.0 >= veri().get("avciSon").getAsDouble()) return false;
		Durum d = durum(p);
		return d.minyonAltin > veri().get("avciEsik").getAsDouble() * d.canavarAltin;
	}

	// --- Tick ----------------------------------------------------------------------------------------------------

	public static void tick(MinecraftServer server, int oyunTick) {
		JsonObject v = veri();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			String y = yavru(p);
			if (y == null) continue;
			Durum d = durum(p);
			int evrim = evrim(p);
			if (evrim >= 2 && d.tuketilen == null) tuket(p, d, y);
			// Bonus ödül: ilki 2:30'da, sonra 60 sn (son evrimden sonra 90 sn)
			if (d.sonrakiBonus == Integer.MIN_VALUE) d.sonrakiBonus = (int) Math.round(v.get("bonusIlk").getAsDouble() * 20);
			if (oyunTick >= d.sonrakiBonus) {
				d.bonus++;
				d.sonrakiBonus = oyunTick + (int) Math.round(v.get(evrim >= 2 ? "bonusAralikSon" : "bonusAralik").getAsDouble() * 20);
			}
			if (Mac.oluMu(p)) continue;
			if (oyunTick % 20 == 0) yavruSaldirisi(p, v);
			if (evrim < 2) continue;
			switch (y) {
				case "kor" -> {
					JsonObject k = v.getAsJsonObject("kor");
					if (oyunTick % (int) Math.round(k.get("yukSure").getAsDouble() * 20) == 0) {
						d.korYuk = Math.min(k.get("enFazla").getAsInt(), d.korYuk + k.get("yukArtis").getAsInt());
					}
				}
				case "yosun" -> {
					if (oyunTick - d.sonHasarAlma >= v.getAsJsonObject("yosun").get("yenilenme").getAsDouble() * 20
							&& Destek.kalkanKalan(p, "yavru_yosun") <= 0) {
						yosunKalkani(p);
					}
				}
				case "ruzgar" -> ruzgarTick(p, d, v.getAsJsonObject("ruzgar"));
				default -> {}
			}
		}
		// Kor yanıkları: saniyede bir gerçek hasar
		Iterator<Yanik> it = YANIKLAR.iterator();
		while (it.hasNext()) {
			Yanik yk = it.next();
			if (!yk.hedef.isAlive() || yk.kalan[0] <= 0) {
				it.remove();
				continue;
			}
			yk.kalan[0]--;
			if (yk.kalan[0] % 20 == 0) Hasar.procHasar(yk.yakan, yk.hedef, yk.saniyelik, Hasar.Tur.GERCEK);
			if (yk.hedef.tickCount % 4 == 0 && yk.hedef.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.FLAME, yk.hedef.getX(), yk.hedef.getY(0.5), yk.hedef.getZ(), 2, 0.25, 0.4, 0.25, 0.01);
			}
		}
	}

	/** Yavru sana saldıran canavarlara (650 birim) saniyede bir gerçek hasar vurur; saldırırken saniyede 6-36 iyileşirsin. */
	private static void yavruSaldirisi(ServerPlayer p, JsonObject v) {
		double r = LolVeri.blok(v.get("saldiriMenzil").getAsDouble());
		Statlar st = Hasar.statlar(p);
		int sv = seviye(p);
		double hasar = aralik(v.getAsJsonArray("saldiriHasar"), sv);
		if (st != null) {
			hasar += st.bonusAd() * v.get("bonusAdOrani").getAsDouble() + st.ap() * v.get("apOrani").getAsDouble()
					+ st.bonusZirh() * v.get("bonusZirhOrani").getAsDouble() + st.bonus("buyuDirenci") * v.get("bonusBuyuDirenciOrani").getAsDouble()
					+ st.bonusCan() * v.get("bonusCanOrani").getAsDouble();
		}
		boolean vurdu = false;
		for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 4, r), x -> x.isAlive() && canavarMi(x))) {
			LivingEntity hedefi = e instanceof OrmanCanavari o ? o.hedef() : e instanceof EpikCanavar ep ? ep.hedef() : null;
			if (hedefi != p) continue;
			double h = hasar;
			// Yavru epik canavarı öldüremez
			if (e instanceof EpikCanavar) h = Math.min(h, Math.max(0, e.getHealth() - 1));
			if (h > 0) Hasar.procHasar(p, e, h, Hasar.Tur.GERCEK);
			if (p.level() instanceof ServerLevel level) {
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY(0.6), e.getZ(), 4, 0.3, 0.3, 0.3, 0);
			}
			vurdu = true;
		}
		if (vurdu) Destek.iyilestir(p, (float) aralik(v.getAsJsonArray("saldiriIyilesme"), sv));
	}

	private static void yosunKalkani(ServerPlayer p) {
		JsonObject y = veri().getAsJsonObject("yosun");
		float miktar = (float) aralik(y.getAsJsonArray("kalkan"), seviye(p));
		float kalan = Destek.kalkanKalan(p, "yavru_yosun");
		if (kalan >= Hasar.olcekle(p, miktar) - 0.01) return;
		Destek.kalkan(p, miktar - (float) (Hasar.lolOlcekli(p) ? kalan : kalan * Hasar.VANILLA_OLCEK), 20 * 60 * 60, "yavru_yosun");
	}

	/** Rüzgâr Yavrusu: çalıda +%30, büyük canavar öldürünce +%45 (1,5 sn'de azalır; çalıda öldürürsen çalıdan çıkana dek %45). */
	private static void ruzgarTick(ServerPlayer p, Durum d, JsonObject r) {
		Statlar st = Hasar.statlar(p);
		if (st == null) return;
		int azalma = (int) Math.round(r.get("azalma").getAsDouble() * 20);
		boolean cali = cali(p);
		if (cali) d.caliKalan = azalma;
		else if (d.caliKalan > 0) d.caliKalan--;
		if (!cali) d.caliOldurme = false;
		double hiz = d.caliKalan * r.get("cali").getAsDouble() / azalma;
		if (d.ruzgarKalan > 0) {
			// Çalıdayken öldürme hızı azalmaz; çalıda öldürülmüşse çalıdan çıkana dek %45
			if (!cali) d.ruzgarKalan--;
			hiz = Math.max(hiz, d.ruzgarKalan * r.get("oldurme").getAsDouble() / azalma);
			if (cali) hiz = Math.max(hiz, d.caliOldurme ? r.get("oldurme").getAsDouble() : r.get("cali").getAsDouble());
		}
		st.kaliciAyarla("hareket", "yavru_ruzgar", hiz);
	}

	/** Çalıda mı? (görüşle aynı tanım: {@link Cali}) */
	static boolean cali(ServerPlayer p) {
		return Cali.icinde(p);
	}

	/** Testler için: kalan tüm durumu bu oyuncu için sıfırla. */
	public static void oyuncuSifirla(ServerPlayer p) {
		DURUMLAR.remove(p.getUUID());
	}

	static { MacDurumu.kaydet("OrmanYavrusu", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
