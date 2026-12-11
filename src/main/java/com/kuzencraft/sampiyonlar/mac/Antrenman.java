package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.network.AntrenmanDurumPayload;
import com.kuzencraft.sampiyonlar.network.AntrenmanPayload;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Antrenman aracı paneli (B14; ayarlar {@code data/sampiyonlar/antrenman.json}).
 * <p>Yalnız tek oyunculu dünyada (tek insan) ya da yöneticide (op) çalışır; birden çok insan katılımcılı gerçek
 * maçta sunucu kapısından reddedilir. Mevcut kukla, bekleme sıfırlama, saat ve dalga kancalarına bağlanır.
 */
public final class Antrenman {
	private static final int ALTIN_ADIMI, EN_FAZLA_ALTIN, SURE_ADIMI_SN, SURE_UZUN_ADIMI_SN, EN_FAZLA_SURE_SN;
	private static final double KUKLA_UZAKLIK;

	static {
		int altin = 1000, enAltin = 100000, sure = 30, uzunSure = 60, enSure = 3600;
		double kukla = 4;
		try (InputStream in = Antrenman.class.getResourceAsStream("/data/sampiyonlar/antrenman.json")) {
			JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			altin = o.get("altinAdimi").getAsInt();
			enAltin = o.get("enFazlaAltin").getAsInt();
			sure = o.get("sureAdimiSn").getAsInt();
			uzunSure = o.get("sureUzunAdimiSn").getAsInt();
			enSure = o.get("enFazlaSureSn").getAsInt();
			kukla = o.get("mcKuklaUzaklik").getAsDouble();
		} catch (Exception e) {
			Sampiyonlar.LOGGER.error("antrenman.json okunamadı; varsayılanlar kullanılıyor", e);
		}
		ALTIN_ADIMI = Math.max(1, altin);
		EN_FAZLA_ALTIN = Math.max(ALTIN_ADIMI, enAltin);
		SURE_ADIMI_SN = Math.max(1, sure);
		SURE_UZUN_ADIMI_SN = Math.max(SURE_ADIMI_SN, uzunSure);
		EN_FAZLA_SURE_SN = Math.max(SURE_UZUN_ADIMI_SN, enSure);
		KUKLA_UZAKLIK = Math.max(1.0, kukla);
	}

	private Antrenman() {}

	public static int altinAdimi() {
		return ALTIN_ADIMI;
	}

	public static int enFazlaAltin() {
		return EN_FAZLA_ALTIN;
	}

	public static int sureAdimiSn() {
		return SURE_ADIMI_SN;
	}

	public static int sureUzunAdimiSn() {
		return SURE_UZUN_ADIMI_SN;
	}

	public static int enFazlaSureSn() {
		return EN_FAZLA_SURE_SN;
	}

	public static double kuklaUzaklik() {
		return KUKLA_UZAKLIK;
	}

	/** Antrenman modu ayarı (minyon/kule durdurma) şu an etkin mi? (ETKİ okuma metodu) */
	public static boolean etkinMi() {
		return Minyonlar.dalgalarKapali || Kule.kulelerKapali;
	}

	/** Birden çok insan katılımcısı olan gerçek bir maç mı? */
	public static boolean gercekMacMi(MinecraftServer server) {
		if (server == null || Mac.asama() == Mac.Asama.BEKLEME) return false;
		int insan = 0;
		for (var en : Mac.istatistikGirdileri()) {
			UUID u = en.getKey();
			ServerPlayer sp = server.getPlayerList().getPlayer(u);
			if (sp == null || !Botlar.botMu(sp)) insan++;
		}
		return insan > 1;
	}

	/** Sunucu yetki kapısı: yalnız tek oyunculuda (tek oyuncu) ya da op'ta; gerçek maçta kapalı. */
	public static boolean yetkiliMi(ServerPlayer p) {
		if (p == null) return false;
		MinecraftServer server = p.level().getServer();
		if (server == null || gercekMacMi(server)) return false;
		if (server.isSingleplayer() && server.getPlayerList().getPlayerCount() <= 1) return true;
		return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(p.createCommandSourceStack());
	}

	/** İstemciden gelen antrenman paketini işle. */
	public static void paketAl(ServerPlayer p, AntrenmanPayload payload) {
		if (payload.islem() == AntrenmanPayload.DURUM_SOR) {
			durumGonder(p, false);
			return;
		}
		String hata = uygula(p, payload.islem(), payload.deger());
		if (hata != null) p.sendOverlayMessage(Ceviri.coz(hata).withStyle(ChatFormatting.RED));
	}

	/** `/sampiyon antrenman` argümansız komutu: yetkiliyse paneli açar. */
	public static boolean ekranAc(ServerPlayer p) {
		if (!yetkiliMi(p)) {
			p.sendSystemMessage(Ceviri.coz(Ceviri.kod("sampiyonlar.antrenman.yetkisiz")).withStyle(ChatFormatting.RED));
			return false;
		}
		durumGonder(p, true);
		return true;
	}

	/** İşlemi sunucu tarafında uygula. @return hata kodu ({@link Ceviri#kod}) ya da null */
	public static String uygula(ServerPlayer p, int islem, int deger) {
		if (!yetkiliMi(p)) return Ceviri.kod("sampiyonlar.antrenman.yetkisiz");
		MinecraftServer server = p.level().getServer();
		PlayerState ps = AbilityManager.durum(p);
		switch (islem) {
			case AntrenmanPayload.BEKLEME_SIFIRLA -> {
				AbilityManager.sayaclariSifirla(p);
				SihirdarBuyuleri.antrenmanBeklemeSifirla(p);
				EsyaPasifleri.aktifBeklemeSifirla(p);
				if (ps != null) StatMotoru.gonder(p, ps);
			}
			case AntrenmanPayload.CAN_MANA_DOLDUR -> {
				p.setHealth(p.getMaxHealth());
				if (ps != null && ps.statlar != null) {
					ps.statlar.mana = ps.statlar.maxMana();
					StatMotoru.gonder(p, ps);
				}
			}
			case AntrenmanPayload.ALTIN_VER -> {
				if (Mac.istatistik(p) == null) return Ceviri.kod("sampiyonlar.antrenman.mac_gerek");
				int miktar = deger > 0 ? Math.min(deger, EN_FAZLA_ALTIN) : ALTIN_ADIMI;
				Dukkan.altinVer(p, miktar);
				Dukkan.gonder(p);
			}
			case AntrenmanPayload.SEVIYE_AYARLA -> {
				if (ps == null || ps.statlar == null) return Ceviri.kod("sampiyonlar.yetenek.once_sec");
				Statlar st = ps.statlar;
				int tavan = Math.max(LolVeri.seviyeTavani(), st.azamiSeviye);
				int hedef = Math.max(1, Math.min(tavan, deger));
				if (hedef < st.seviye) {
					st.macBasi();
					st.azamiSeviye = tavan;
				}
				while (st.seviye < hedef) {
					int gerek = LolVeri.sonrakiTp(st.seviye, st.azamiSeviye);
					if (gerek <= 0) break;
					st.tpEkle(gerek);
				}
				StatMotoru.uygula(p, st);
				StatMotoru.gonder(p, ps);
			}
			case AntrenmanPayload.KUKLA_DUSMAN -> Kukla.oyuncuyaKoy(p, false, KUKLA_UZAKLIK);
			case AntrenmanPayload.KUKLA_DOST -> Kukla.oyuncuyaKoy(p, true, KUKLA_UZAKLIK);
			case AntrenmanPayload.KUKLA_TEMIZLE -> Kukla.temizle(server);
			case AntrenmanPayload.MINYON_DEGISTIR -> {
				if (deger == 1) Minyonlar.dalgalarKapali = false;
				else if (deger == 2) Minyonlar.dalgalarKapali = true;
				else Minyonlar.dalgalarKapali = !Minyonlar.dalgalarKapali;
			}
			case AntrenmanPayload.KULE_DEGISTIR -> {
				if (deger == 1) Kule.kulelerKapali = false;
				else if (deger == 2) Kule.kulelerKapali = true;
				else Kule.kulelerKapali = !Kule.kulelerKapali;
			}
			case AntrenmanPayload.SURE_ILERI -> {
				int sn = deger > 0 ? Math.min(deger, EN_FAZLA_SURE_SN) : SURE_ADIMI_SN;
				Mac.oyunSuresiAyarla(Mac.oyunSuresi() + sn * 20);
			}
			default -> { return null; }
		}
		durumGonder(p, false);
		return null;
	}

	public static void durumGonder(ServerPlayer p, boolean ekranAc) {
		if (!ServerPlayNetworking.canSend(p, AntrenmanDurumPayload.TYPE)) return;
		PlayerState ps = AbilityManager.durum(p);
		int sv = ps != null && ps.statlar != null ? ps.statlar.seviye : 1;
		int azami = ps != null && ps.statlar != null ? Math.max(LolVeri.seviyeTavani(), ps.statlar.azamiSeviye) : LolVeri.seviyeTavani();
		ServerPlayNetworking.send(p, new AntrenmanDurumPayload(
				yetkiliMi(p), ekranAc, Minyonlar.dalgalarKapali, Kule.kulelerKapali,
				Mac.oyunSuresi() / 20, sv, azami));
	}

	public static void sifirla() {
		Minyonlar.dalgalarKapali = false;
		Kule.kulelerKapali = false;
	}

	static { MacDurumu.kaydet("Antrenman", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); } // sıfırlama defteri
}
