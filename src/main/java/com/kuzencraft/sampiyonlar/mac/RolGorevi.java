package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Rol görevleri (B2 / B16; Yama 26.1–26.12, lol/mac.json → rolGorevi):
 * <ul>
 *   <li><b>Orta</b>: puan tamamlanınca 2. kademe çizme bedava 3. kademeye dönüşür + sonraki alımlar açılır + +%8 bonus SG ve +%8 YG.</li>
 *   <li><b>Üst</b>: seviye tavanı 20 + 600 TP + öldürme/asistte +80 sabit TP + diğer kaynaklardan +%11 TP + Işınlanma varışında 10 sn %35 azami can kalkanı.</li>
 *   <li><b>Alt</b>: 300 altın + minyon başına +2, öldürme/asist başına +40 ek altın (ödül birikimine girmez).</li>
 *   <li><b>Destek</b>: {@link DestekGorevi} (800g) tamamlanınca tamamlanır; Kontrol Totemi fiyatı 40 altın olur.</li>
 *   <li><b>Orman</b>: {@link OrmanYavrusu#evrim(ServerPlayer)} &gt;= 2 olunca tamamlanır; büyük canavarda +10 altın ve +10 TP, ormanda/nehirde +%4 hareket hızı (savaş dışında +%8).</li>
 * </ul>
 */
public final class RolGorevi {
	private RolGorevi() {}

	private static final class Durum {
		int puan;
		boolean tamamlandi;
	}

	private static final Map<UUID, Durum> DURUMLAR = new HashMap<>();

	private static JsonObject v() {
		return LolVeri.mac().getAsJsonObject("rolGorevi");
	}

	private static Durum durum(ServerPlayer p) {
		return DURUMLAR.computeIfAbsent(p.getUUID(), u -> new Durum());
	}

	public static void sifirla() {
		DURUMLAR.clear();
	}

	// --- Public okuma metotları (ETKİ) ------------------------------------------------------------------

	/** Oyuncunun mevcut rol görevi puanı. */
	public static int puan(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d == null ? 0 : d.puan;
	}

	/** Oyuncunun rol görevi tamamlandı mı? */
	public static boolean tamamlandi(ServerPlayer p) {
		Durum d = DURUMLAR.get(p.getUUID());
		return d != null && d.tamamlandi;
	}

	// --- İlerleme & tamamlama ---------------------------------------------------------------------------

	public static int hedefPuan(String rol) {
		JsonObject rg = v();
		if (!rg.has(rol)) return 0;
		JsonObject alt = rg.getAsJsonObject(rol);
		return alt.has("hedefPuan") ? alt.get("hedefPuan").getAsInt() : 0;
	}

	/** Puanlı roller (ust, orta, alt) için puan ekle. */
	public static void puanEkle(ServerPlayer p, int miktar) {
		if (p == null || miktar <= 0 || Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p)) return;
		String rol = Roller.rol(p);
		if (!"ust".equals(rol) && !"orta".equals(rol) && !"alt".equals(rol)) return;
		Durum d = durum(p);
		if (d.tamamlandi) return;
		int hedef = hedefPuan(rol);
		d.puan = Math.min(hedef, d.puan + miktar);
		if (d.puan >= hedef) tamamla(p, rol, d);
	}

	/** Destek görevi (B1) tamamlandığında çağrılır. */
	public static void destekTamamla(ServerPlayer p) {
		if (p == null || !"destek".equals(Roller.rol(p))) return;
		tamamla(p, "destek", durum(p));
	}

	/** Orman yavrusu son evrime (2) ulaştığında çağrılır. */
	public static void ormanTamamla(ServerPlayer p) {
		if (p == null || !"orman".equals(Roller.rol(p))) return;
		tamamla(p, "orman", durum(p));
	}

	private static void tamamla(ServerPlayer p, String rol, Durum d) {
		if (d.tamamlandi) return;
		d.tamamlandi = true;
		p.sendSystemMessage(Component.translatable("sampiyonlar.gorev.tamamlandi",
				Component.translatable("sampiyonlar.rol." + rol)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		Sesler.kisisel(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.2F);
		switch (rol) {
			case "orta" -> {
				cizmeYukselt(p);
				ortaStatlariEsitle(p, true);
				Dukkan.gonder(p);
			}
			case "ust" -> {
				JsonObject ust = v().getAsJsonObject("ust");
				PlayerState ps = AbilityManager.durum(p);
				if (ps != null && ps.statlar != null) {
					ps.statlar.azamiSeviye = ust.get("seviyeTavani").getAsInt();
					StatMotoru.tpVer(p, ps.statlar, ust.get("odulTp").getAsInt());
				}
			}
			case "alt" -> {
				int odul = v().getAsJsonObject("alt").get("odulAltin").getAsInt();
				Dukkan.gorevYuvasiAc(p); // çizme görev yuvasına taşınır, bir eşya yuvası boşalır (A16)
				Dukkan.altinVer(p, odul);
			}
			case "destek" -> Dukkan.gonder(p);
			case "orman" -> ormanHiziEsitle(p, Mac.oyunSuresi(), true);
			default -> {}
		}
	}

	/** Orta rol görevi tamamlanınca eldeki 2. kademe çizmeyi bedava 3. kademeye dönüştürür. */
	private static void cizmeYukselt(ServerPlayer p) {
		Mac.Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		for (int i = 0; i < Dukkan.yuvaSayisi(s); i++) {
			String mevcut = s.esyalar.get(i);
			if (mevcut.isEmpty()) continue;
			String hedef = ucuncuKademeCizme(mevcut);
			if (hedef != null) {
				Dukkan.donustur(p, mevcut, hedef);
				Dukkan.gonder(p);
				break;
			}
		}
	}

	/** Verilen 2. kademe çizme için 3. kademe karşılığını döndürür; yoksa null. */
	public static String ucuncuKademeCizme(String ikinciKademeId) {
		for (Map.Entry<String, JsonElement> en : LolVeri.ekonomi().getAsJsonObject("esyalar").entrySet()) {
			JsonObject e = en.getValue().getAsJsonObject();
			if (!e.has("rolGorevi") || !"orta".equals(e.get("rolGorevi").getAsString())) continue;
			if (!e.has("parcalar")) continue;
			for (JsonElement p : e.getAsJsonArray("parcalar")) {
				if (ikinciKademeId.equals(p.getAsString())) return en.getKey();
			}
		}
		return null;
	}

	// --- Oyun içi ödül kancaları -------------------------------------------------------------------------

	public static int seviyeTavani(ServerPlayer p) {
		if ("ust".equals(Roller.rol(p)) && tamamlandi(p)) {
			return v().getAsJsonObject("ust").get("seviyeTavani").getAsInt();
		}
		return LolVeri.seviyeTavani();
	}

	public static double tpCarpani(ServerPlayer p) {
		if ("ust".equals(Roller.rol(p)) && tamamlandi(p)) {
			return 1.0 + v().getAsJsonObject("ust").get("tpCarpan").getAsDouble();
		}
		return 1.0;
	}

	/** Üst görevi tamamlanmış oyuncunun Işınlanma varış kalkanı (%30 azami can, 30 sn). */
	public static void isinlanmaVardi(ServerPlayer p) {
		if (!"ust".equals(Roller.rol(p)) || !tamamlandi(p)) return;
		JsonObject ust = v().getAsJsonObject("ust");
		float lolCan = (float) (Hasar.lolCan(p, p.getMaxHealth()) * ust.get("isinlanmaKalkanOran").getAsDouble());
		int sure = (int) Math.round(ust.get("isinlanmaKalkanSure").getAsDouble() * 20);
		Destek.kalkan(p, lolCan, sure, "rol_ust_isinlanma");
	}

	public static boolean ortaAcik(ServerPlayer p) {
		return "orta".equals(Roller.rol(p)) && tamamlandi(p);
	}

	public static int kontrolTotemiFiyati(ServerPlayer p, int normalFiyat) {
		return kontrolTotemiFiyati(tamamlandi(p) ? Roller.rol(p) : "", normalFiyat);
	}

	/** İstemciden / bilinen rolden Kontrol Totemi indirimli fiyatı. */
	public static int kontrolTotemiFiyati(String rolTamam, int normalFiyat) {
		if ("destek".equals(rolTamam)) {
			return v().getAsJsonObject("destek").get("kontrolFiyat").getAsInt();
		}
		return normalFiyat;
	}

	/**
	 * Alt görevi tamamlanmış oyuncunun öldürdüğü minyon başına ek altını (wiki Role Quests, Bot Lane: "Minion kills grant 2
	 * bonus gold"); değilse 0. Ek altın ödül birikimine girmez ({@link Dukkan#gvAltinVer(ServerPlayer, int, int, net.minecraft.world.entity.Entity)}).
	 */
	public static int minyonEkAltin(ServerPlayer p) {
		return altTamam(p) ? v().getAsJsonObject("alt").get("minyonEkAltin").getAsInt() : 0;
	}

	/** Alt görevi tamamlanmış oyuncunun öldürme/asist başına ek altını (wiki: "Champion takedowns grant 40 bonus gold"); değilse 0. */
	public static int katilimEkAltin(ServerPlayer p) {
		return altTamam(p) ? v().getAsJsonObject("alt").get("katilimEkAltin").getAsInt() : 0;
	}

	private static boolean altTamam(ServerPlayer p) {
		return p != null && "alt".equals(Roller.rol(p)) && tamamlandi(p);
	}

	/** Orman görevi tamamlanmış oyuncunun büyük canavar başına ek altını (ödül birikimine girmez); değilse 0. */
	public static int ormanKampEkAltin(ServerPlayer p) {
		return ormanTamam(p) ? v().getAsJsonObject("orman").get("kampEkAltin").getAsInt() : 0;
	}

	/** Orman görevi tamamlanmış oyuncunun büyük canavar başına ek TP'si; değilse 0. */
	public static int ormanKampEkTp(ServerPlayer p) {
		return ormanTamam(p) ? v().getAsJsonObject("orman").get("kampEkTp").getAsInt() : 0;
	}

	private static boolean ormanTamam(ServerPlayer p) {
		return p != null && "orman".equals(Roller.rol(p)) && tamamlandi(p);
	}

	/** Oyuncu orman kamplarından birine ya da nehir (yengeç yolu / ejder-baron hattı) yakınına girdi mi? */
	public static boolean ormandaVeyaNehirde(ServerPlayer p) {
		if (p == null) return false;
		VadiNoktalari vn = VadiNoktalari.get(p.level().getServer());
		if (vn == null) return false;
		JsonObject orm = v().getAsJsonObject("orman");
		double or = orm.get("mcOrmanYaricap").getAsDouble();
		double orKare = or * or;
		double px = p.getX(), pz = p.getZ();
		for (var k : vn.kamplar()) { // erişici: dünya koordinatı (alan hazır haritada null; Vadi gerçek dünyaya kurulunca kaymış)
			double dx = px - k.x, dz = pz - k.z;
			if (dx * dx + dz * dz <= orKare) return true;
		}
		double nr = orm.get("mcNehirYaricap").getAsDouble();
		double nrKare = nr * nr;
		VadiNoktalari.Us[] ust = vn.yengecYolu("ust"), alt = vn.yengecYolu("alt");
		if (noktaCizgiKare(px, pz, ust) <= nrKare || noktaCizgiKare(px, pz, alt) <= nrKare) return true;
		if (ust == null && alt == null && vn.ejderTurbesi() != null && vn.baronTurbesi() != null) {
			return noktaCizgiKare(px, pz, new VadiNoktalari.Us[] {vn.ejderTurbesi(), vn.baronTurbesi()}) <= nrKare;
		}
		return false;
	}

	private static double noktaCizgiKare(double px, double pz, VadiNoktalari.Us[] cizgi) {
		if (cizgi == null || cizgi.length < 2 || cizgi[0] == null || cizgi[1] == null) return Double.POSITIVE_INFINITY;
		double ax = cizgi[0].x, az = cizgi[0].z, bx = cizgi[1].x, bz = cizgi[1].z;
		double abx = bx - ax, abz = bz - az;
		double lenKare = abx * abx + abz * abz;
		if (lenKare <= 1e-6) {
			double dx = px - ax, dz = pz - az;
			return dx * dx + dz * dz;
		}
		double t = Math.max(0.0, Math.min(1.0, ((px - ax) * abx + (pz - az) * abz) / lenKare));
		double cx = ax + t * abx, cz = az + t * abz;
		double dx = px - cx, dz = pz - cz;
		return dx * dx + dz * dz;
	}

	/** Maç sonu / başı ({@code Dukkan.bonuslariTemizle}): rol görevi stat bonusları kalmasın (maç dışında +%8 SG/YG, ormanda hız). */
	public static void statlariTemizle(Statlar st) {
		st.kaliciAyarla("bonusAdCarpan", "rol_orta", 0);
		st.kaliciAyarla("apCarpan", "rol_orta", 0);
		st.kaliciAyarla("hareket", "rol_orman_hiz", 0);
	}

	private static void ortaStatlariEsitle(ServerPlayer p, boolean aktif) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return;
		Statlar st = ps.statlar;
		JsonObject orta = v().getAsJsonObject("orta");
		double hedefAd = aktif ? orta.get("bonusAdOran").getAsDouble() : 0.0;
		double hedefAp = aktif ? orta.get("apOran").getAsDouble() : 0.0;
		if (Math.abs(st.kalici("bonusAdCarpan", "rol_orta") - hedefAd) > 1e-9
				|| Math.abs(st.kalici("apCarpan", "rol_orta") - hedefAp) > 1e-9) {
			st.kaliciAyarla("bonusAdCarpan", "rol_orta", hedefAd);
			st.kaliciAyarla("apCarpan", "rol_orta", hedefAp);
			StatMotoru.uygula(p, st);
		}
	}

	private static void ormanHiziEsitle(ServerPlayer p, int oyunTick, boolean aktif) {
		PlayerState ps = AbilityManager.durum(p);
		if (ps == null || ps.statlar == null) return;
		Statlar st = ps.statlar;
		double hedef = 0.0;
		if (aktif && ormandaVeyaNehirde(p)) {
			JsonObject orm = v().getAsJsonObject("orman");
			int savasDisi = (int) Math.round(orm.get("savasDisiSure").getAsDouble() * 20);
			boolean ooc = oyunTick - Epikler.sonSavasMinyonsuz(p) >= savasDisi;
			hedef = orm.get(ooc ? "hizSavasDisi" : "hizSavas").getAsDouble();
		}
		if (Math.abs(st.kalici("hareket", "rol_orman_hiz") - hedef) > 1e-9) {
			st.kaliciAyarla("hareket", "rol_orman_hiz", hedef);
			StatMotoru.uygula(p, st);
		}
	}

	public static int geriCagirSureTick(ServerPlayer p, int normalSure) {
		return normalSure;
	}

	public static void geriCagirTamamlandi(ServerPlayer p) {
		// Güçlendirilmiş Geri Çağırma Yama 26.9'da kaldırıldı
	}

	/** Şampiyon öldürme/asist katılımında puan ve tamamlanmış Üst görevi için +80 sabit TP. */
	public static void katilim(ServerPlayer p) {
		if (p == null || Mac.asama() != Mac.Asama.OYUN || !Mac.katilimciMi(p)) return;
		puanEkle(p, v().get("katilimPuan").getAsInt());
		if ("ust".equals(Roller.rol(p)) && tamamlandi(p)) {
			PlayerState ps = AbilityManager.durum(p);
			if (ps != null && ps.statlar != null) {
				StatMotoru.tpVerSabit(p, ps.statlar, v().getAsJsonObject("ust").get("katilimTp").getAsInt());
			}
		}
	}

	/** Minyon öldürme puanı. */
	public static void minyonOldu(ServerPlayer p) {
		if (p != null) puanEkle(p, v().get("minyonPuan").getAsInt());
	}

	/** Yapı (kule) yıkım/kaplama puanı. */
	public static void yapiPuan(ServerPlayer p) {
		if (p != null) puanEkle(p, v().get("yapiPuan").getAsInt());
	}

	/** Her tick Mac.oyunTick çağırır. */
	public static void tick(MinecraftServer server, int oyunTick) {
		JsonObject rg = v();
		int aralik = Math.max(1, (int) Math.round(rg.get("puanAralik").getAsDouble() * 20));
		int pasif = rg.get("pasifPuan").getAsInt();
		for (ServerPlayer p : Mac.katilimcilar(server)) {
			if (oyunTick % aralik == 0) puanEkle(p, pasif);
			String rol = Roller.rol(p);
			if ("orman".equals(rol) && !tamamlandi(p) && OrmanYavrusu.evrim(p) >= 2) ormanTamamla(p);
			if ("destek".equals(rol) && !tamamlandi(p) && DestekGorevi.gorevTamam(p)) destekTamamla(p);
			boolean tamam = tamamlandi(p);
			ortaStatlariEsitle(p, tamam && "orta".equals(rol));
			ormanHiziEsitle(p, oyunTick, tamam && "orman".equals(rol));
		}
	}

	static { MacDurumu.kaydet("RolGorevi", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
