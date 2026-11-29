package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Bot;
import com.kuzencraft.sampiyonlar.mac.BotTakim;
import com.kuzencraft.sampiyonlar.mac.BotZeka;
import com.kuzencraft.sampiyonlar.mac.Botlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Bot üs savunması (Fable 2 F32 / İ7; hazır Vadi haritası): mavinin orta dış ve iç kulesi yıkık, üç mavi bot üst koridorun
 * ilk üçte birinde. Rakip minyon dalgası (6 minyon, ikisi süper) orta inhibitör kulesinin önüne konunca takım beyni yapıyı savunmaya alır
 * ({@link BotTakim#savunulan}), bütün takımı değil tehdit kadar botu (6 minyon → 2) gönderir; en az bir bot yapıya varır
 * ve minyonlar temizlenir. Tehdit bitince savunma hemen bırakılmaz (histerezis), birkaç saniye sonra biter. Minyon dalgaları
 * kapalı, kırmızı bot üssünde elle (kıpırdamaz).
 */
@Katman(Katman.ORTA)
public class BotSavunmaTest extends TestTabani {
	private static List<Bot> botlar(String takim) {
		List<Bot> l = new ArrayList<>();
		for (Bot b : Botlar.hepsi()) if (takim.equals(Takimlar.takimi(b))) l.add(b);
		return l;
	}

	private static String f(double d) {
		return String.format(Locale.ROOT, "%.1f", d);
	}

	private static VadiYapisi yapi(String takim, String koridor, VadiYapisi.Tur tur) {
		for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive() && takim.equals(y.takim()) && koridor.equals(y.koridor) && y.tur() == tur) return y;
		return null;
	}

	private static double yatay(Vec3 a, Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/** Mavi koridor yolunda (mavi nexusundan) {@code p}'ye en yakın noktanın sırası. */
	private static int enYakinSira(List<Vec3> yol, Vec3 p) {
		int en = 0;
		for (int i = 1; i < yol.size(); i++) if (yatay(yol.get(i), p) < yatay(yol.get(en), p)) en = i;
		return en;
	}

	private static int canliKirmiziMinyon() {
		int n = 0;
		for (Minyon m : Minyonlar.canli()) if (m.isAlive() && Takimlar.KIRMIZI.equals(m.takim())) n++;
		return n;
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			s = dunya.getServer();
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(x -> VadiHaritasi.kuruluyor()) && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(x -> VadiNoktalari.unut());
			s.runCommand("gamerule advance_time false");
			s.runCommand("time set noon");
			s.runCommand("gamemode spectator @p");
			// Roller sırayla (orta, üst, alt); komutun üçüncü sözcüğü zorluktur, rol değil
			String ekleme = s.computeOnServer(x -> {
				StringBuilder h = new StringBuilder();
				for (String c : new String[] {"kara_buyucu", "kanli_balta", "buz_okcusu"}) {
					String e = Botlar.ekle(x, Takimlar.MAVI, c, BotZeka.Zorluk.ORTA);
					if (e != null) h.append(e).append(' ');
				}
				String e = Botlar.ekle(x, Takimlar.KIRMIZI, "tas_dev", BotZeka.Zorluk.ORTA);
				if (e != null) h.append(e);
				return h + "/" + botlar(Takimlar.MAVI).size() + "/" + botlar(Takimlar.KIRMIZI).size();
			});
			kontrol("üç mavi, bir kırmızı bot eklendi", ekleme, ekleme.equals("/3/1"));
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("maç dört botla başladı", hata, hata == null);
			int t = 0;
			while (Mac.asama() != Mac.Asama.OYUN && t < 20 * 60) {
				c.waitTicks(20);
				t += 20;
			}
			kontrol("oyun başladı (" + t / 20 + " sn)", Mac.asama(), Mac.asama() == Mac.Asama.OYUN);
			s.runOnServer(x -> {
				Minyonlar.dalgalarKapali = true;
				for (Bot b : botlar(Takimlar.KIRMIZI)) b.zeka().elle = true;
			});

			// --- Mavinin orta dış + iç kulesi yıkılır; mavi botlar üst koridorun ortasına ---
			String hazir = s.computeOnServer(x -> {
				ServerLevel l = VadiBoyutu.seviye(x);
				int yikilan = 0;
				for (VadiYapisi y : new ArrayList<>(Yapilar.hepsi())) {
					if (Takimlar.MAVI.equals(y.takim()) && "orta".equals(y.koridor) && (y.tur() == VadiYapisi.Tur.DIS || y.tur() == VadiYapisi.Tur.IC)) {
						y.kill(l);
						yikilan++;
					}
				}
				List<Vec3> ust = VadiNoktalari.get(x).koridor("ust");
				Vec3 p = ust.get(ust.size() / 3);
				int i = 0;
				for (Bot b : botlar(Takimlar.MAVI)) {
					double bx = p.x + i * 1.5, bz = p.z;
					b.teleportTo(l, bx, VadiNoktalari.guvenliY(l, bx, 12, bz), bz, Set.of(), 0, 0, true);
					b.setHealth(b.getMaxHealth());
					i++;
				}
				VadiYapisi ik = yapi(Takimlar.MAVI, "orta", VadiYapisi.Tur.INHIB_KULE);
				return yikilan + "/" + (ik != null && !ik.korunuyor());
			});
			kontrol("mavinin orta dış ve iç kulesi yıkıldı, inhibitör kulesi saldırılabilir", hazir, hazir.equals("2/true"));
			c.waitTicks(40);
			boolean bastaYok = s.computeOnServer(x -> BotTakim.get(Takimlar.MAVI).savunulan() == null);
			kontrol("tehdit yokken savunma yok", bastaYok, bastaYok);

			// --- Kırmızı dalga (6 minyon) inhibitör kulesinin önüne ---
			Vec3 kuleYeri = s.computeOnServer(x -> {
				VadiYapisi ik = yapi(Takimlar.MAVI, "orta", VadiYapisi.Tur.INHIB_KULE);
				List<Vec3> yol = VadiNoktalari.get(x).koridor("orta");
				int sira = enYakinSira(yol, ik.position());
				// Kulenin ~10 blok önü (kırmızı tarafa doğru, yol çizgisi üzerinde; yol noktaları seyrek)
				Vec3 on = yol.get(sira);
				for (int j = sira; j + 1 < yol.size() && yatay(on, ik.position()) < 10; j++) {
					Vec3 a = yol.get(j), b = yol.get(j + 1);
					for (double u = 0; u <= 1 && yatay(on, ik.position()) < 10; u += 0.02) on = a.lerp(b, u);
				}
				ServerLevel l = VadiBoyutu.seviye(x);
				// İki süper minyon: kule dalgayı tek başına hemen eritemesin (savunucunun varması ölçülsün)
				Minyon.Tur[] turler = {Minyon.Tur.SUPER, Minyon.Tur.SUPER, Minyon.Tur.YAKIN, Minyon.Tur.YAKIN, Minyon.Tur.BUYUCU, Minyon.Tur.BUYUCU};
				for (int k = 0; k < turler.length; k++) {
					Minyon m = Minyonlar.dogur(x, Takimlar.KIRMIZI, "orta", turler[k], Mac.oyunSuresi());
					if (m == null) continue;
					double mx = on.x + (k % 3) - 1, mz = on.z + k / 3;
					m.teleportTo(l, mx, VadiNoktalari.guvenliY(l, mx, 12, mz), mz, Set.of(), 0, 0, true);
				}
				return ik.position();
			});
			int dogan = s.computeOnServer(x -> canliKirmiziMinyon());
			kontrol("kırmızı minyonlar doğdu", dogan, dogan == 6);
			String ilkUzaklik = s.computeOnServer(x -> {
				StringBuilder sb = new StringBuilder();
				for (Bot b : botlar(Takimlar.MAVI)) sb.append(f(yatay(b.position(), kuleYeri))).append(' ');
				return sb.toString().trim();
			});
			satir("mavi botların kuleye uzaklığı: " + ilkUzaklik);
			c.waitTicks(20);
			String minyonlar = s.computeOnServer(x -> {
				StringBuilder sb = new StringBuilder();
				for (Minyon m : Minyonlar.canli()) {
					if (m.isAlive() && Takimlar.KIRMIZI.equals(m.takim())) sb.append(f(yatay(m.position(), kuleYeri))).append(m.hedef() == null ? "" : "*").append(' ');
				}
				return sb.toString().trim() + " / puan " + f(BotTakim.get(Takimlar.MAVI).savunmaPuani);
			});
			satir("kırmızı minyonların kuleye uzaklığı (* = hedefi var) / tehdit puanı: " + minyonlar);

			// Savunma başlar: savunulan üs yapısı, tehdit kadar (2) bot atanır
			int bas = bekle(20 * 5, x -> BotTakim.get(Takimlar.MAVI).savunulan() != null);
			kontrol("savunma başladı (" + f(bas / 20.0) + " sn)", bas, bas >= 0);
			String atanan = s.computeOnServer(x -> {
				BotTakim tk = BotTakim.get(Takimlar.MAVI);
				int n = 0;
				for (Bot b : botlar(Takimlar.MAVI)) if (tk.savunuyor(b)) n++;
				LivingEntity sv = tk.savunulan();
				return n + "/" + (sv instanceof VadiYapisi y ? y.tur().id + "/" + y.koridor : String.valueOf(sv)) + "/puan " + f(tk.savunmaPuani);
			});
			satir("atanan savunucu / yapı / puan: " + atanan);
			int atananSayi = Integer.parseInt(atanan.split("/")[0]);
			kontrol("tehdit kadar savunucu (6 minyon → 2; bütün takım değil)", atananSayi, atananSayi == 2);

			// En az bir mavi bot yapıya (25 blok) varır; minyonlar temizlenir
			int vardi = -1, temiz = -1;
			int enCokSavunan = 0;
			for (t = 0; t < 20 * 60 && temiz < 0; t += 10) {
				c.waitTicks(10);
				int[] o = s.computeOnServer(x -> {
					int yakin = 0;
					for (Bot b : botlar(Takimlar.MAVI)) if (!Mac.oluMu(b) && yatay(b.position(), kuleYeri) < 25) yakin++;
					return new int[] {yakin, canliKirmiziMinyon()};
				});
				enCokSavunan = Math.max(enCokSavunan, o[0]);
				if (vardi < 0 && o[0] > 0) vardi = t;
				if (o[1] == 0) temiz = t;
			}
			satir("yapıya varan en çok mavi bot: " + enCokSavunan);
			c.takeScreenshot("botsavunma-savunma");
			kontrol("bir mavi bot yapıya vardı (" + f(vardi / 20.0) + " sn)", vardi, vardi >= 0 && vardi <= 20 * 35);
			kontrol("kırmızı minyonlar temizlendi (" + f(temiz / 20.0) + " sn)", temiz, temiz >= 0);

			// Histerezis: tehdit bittikten hemen sonra savunma sürer, birkaç saniye sonra biter
			boolean suruyor = s.computeOnServer(x -> BotTakim.get(Takimlar.MAVI).savunulan() != null);
			kontrol("tehdit bitince savunma hemen bırakılmıyor (histerezis)", suruyor, suruyor);
			int bitti = bekle(20 * 20, x -> BotTakim.get(Takimlar.MAVI).savunulan() == null);
			kontrol("savunma birkaç saniye sonra bitti (" + f(bitti / 20.0) + " sn)", bitti, bitti >= 20 * 3);

			s.runOnServer(x -> {
				Mac.iptal(x);
				Botlar.temizle(x);
			});
			c.waitTicks(10);
		}
		bitir("BotSavunmaTest");
	}
}
