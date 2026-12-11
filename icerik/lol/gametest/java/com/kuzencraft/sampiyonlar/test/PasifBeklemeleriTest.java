package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.client.EsyaHud;
import com.kuzencraft.sampiyonlar.client.MacHud;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.champion.champions.FitilCini;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.network.MacPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * Beklemeli şampiyon pasifleri pasif yuvasında (Ar-Ge 23 A17, {@code Champion.pasifBeklemesi} + {@code kalanBekleme}). Her
 * bağlanan şampiyon için: pasifin kendi sayacı ileri alınınca kanca {kalan, toplam} verir, toplam json'daki beklemeyle aynı
 * (seviye kademeli olanlarda dizideki değerlerden biri), istemciye ({@code StatPayload.pasifKalan/pasifToplam}) gelir ve
 * azalır; {@code hudYuk} bekleme sayacına bağlı değil (yuvada sayı iki kez yazılmaz). Gerçek yol: Ziggs'in (Fitil Cini)
 * güçlü vuruşu kuklaya vurunca bekleme başlar; Malphite'in (Taş Dev) Granit Kalkanı kırılınca yeniden oluşma süresi başlar.
 * Hazırken ve şampiyon bırakılınca 0. Görüntü "pasif-beklemeleri-*".
 */
@Katman(Katman.HIZLI)
public class PasifBeklemeleriTest extends TestTabani {
	/** Ölçülecek bekleme: hazır zamanı / son hasar tick'i bu kadar ileri alınır (her toplamdan küçük). */
	private static final int ILERI = 40;

	/** Bağlanan şampiyon, sayaç alanı (Veri içinde) ve json'dan beklenen toplamlar (tick). */
	private record Bag(String id, String alan, Function<PlayerState, Set<Long>> toplam) {}

	private static Set<Long> tek(String id, String anahtar) {
		return Set.of(Math.round(LolVeri.get(id).pasif.d(anahtar) * 20));
	}

	private static Set<Long> dizi(String id, String anahtar) {
		Set<Long> s = new HashSet<>();
		for (var e : LolVeri.get(id).pasif.dizi(anahtar)) s.add(Math.round(e.getAsDouble() * 20));
		return s;
	}

	private static final List<Bag> BAGLI = List.of(
			new Bag("buhar_golemi", "bariyerHazir", d -> tek("buhar_golemi", "bekleme")),
			new Bag("demir_boynuz", "kukremeHazir", d -> tek("demir_boynuz", "bekleme")),
			new Bag("denge_bekcisi", "pasifHazir", d -> tek("denge_bekcisi", "bekleme")),
			new Bag("fitil_cini", "fitilHazir", d -> tek("fitil_cini", "bekleme")),
			new Bag("kucuk_cekic", "pasifHazir", d -> dizi("kucuk_cekic", "bekleme")),
			new Bag("diken_bahcivan", "sonrakiBahce", d -> {
				var p = LolVeri.get("diken_bahcivan").pasif;
				return Set.of(Math.round(LolVeri.seviyeArasi(p.d("aralik", 1), p.d("aralik", 2), d.statlar.seviye) * 20));
			}),
			new Bag("tas_dev", "sonHasarTick", d -> dizi("tas_dev", "bekleme")));

	@Override
	public void runTest(ClientGameTestContext context) {
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule spawn_mobs false");
			c.getInput().resizeWindow(1920, 1080);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), Takimlar.MAVI));

			for (Bag b : BAGLI) {
				hazirla(b.id());
				macta();
				String sonuc = s.computeOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					PlayerState d = AbilityManager.durum(p);
					int[] hazir = d.sampiyon.pasifBeklemesi(p, d);
					int yuk0 = d.sampiyon.hudYuk(p, d);
					p.setAbsorptionAmount(0); // Taş Dev: kalkan yokken sayar
					if (b.alan().equals("sonHasarTick")) yaz(d.veri, b.alan(), p.tickCount); // az önce hasar aldı: tam gecikme
					else yaz(d.veri, b.alan(), p.level().getGameTime() + ILERI);
					int[] k = d.sampiyon.pasifBeklemesi(p, d);
					int yuk1 = d.sampiyon.hudYuk(p, d);
					Set<Long> beklenen = b.toplam().apply(d);
					boolean kalanDogru = b.alan().equals("sonHasarTick") ? k[0] == k[1] : k[0] == ILERI;
					return (hazir[0] == 0 || b.id().equals("diken_bahcivan") ? "" : "hazirken " + hazir[0] + "; ") + (kalanDogru ? "" : "kalan " + k[0] + "; ")
							+ (beklenen.contains((long) k[1]) ? "" : "toplam " + k[1] + " beklenen " + beklenen + "; ")
							+ (yuk0 == yuk1 ? "" : "hudYuk beklemeye bagli " + yuk0 + "->" + yuk1 + "; ") + "|" + k[0] + "/" + k[1];
				});
				String hata = sonuc.substring(0, sonuc.indexOf('|'));
				int[] sunucu = java.util.Arrays.stream(sonuc.substring(sonuc.indexOf('|') + 1).split("/")).mapToInt(Integer::parseInt).toArray();
				kontrol(b.id() + ": kanca (hazirken 0, kalan, json toplami, hudYuk bagimsiz) " + sunucu[0] + "/" + sunucu[1], hata, hata.isEmpty());
				int[] istemci = istemciBekle(sunucu[1]);
				c.waitTicks(10);
				int sonra = c.computeOnClient(mc -> SampiyonlarClient.stat.pasifKalan());
				kontrol(b.id() + ": istemciye geldi, toplam ayni, kalan azaliyor", istemci[0] + "/" + istemci[1] + " -> " + sonra,
						istemci[1] == sunucu[1] && istemci[0] > 0 && istemci[0] <= sunucu[0] && sonra < istemci[0]);
				if (b.id().equals("buhar_golemi")) {
					c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
					c.takeScreenshot("pasif-beklemeleri-buhar-golemi");
				}
			}

			// Gerçek yol 1: Ziggs'in hazır güçlü vuruşu kuklaya vurunca bekleme başlar (json toplamı)
			hazirla("fitil_cini");
			macta();
			int kukla = kukla(0, 2.5);
			s.runOnServer(sv -> FitilCini.fitilHazirla(oyuncu(sv), durum(sv)));
			int[] once = s.computeOnServer(sv -> durum(sv).sampiyon.pasifBeklemesi(oyuncu(sv), durum(sv)));
			saldir(kukla);
			c.waitTicks(2);
			int[] sonra = s.computeOnServer(sv -> durum(sv).sampiyon.pasifBeklemesi(oyuncu(sv), durum(sv)));
			long fitilToplam = tek("fitil_cini", "bekleme").iterator().next();
			kontrol("Ziggs: vurustan once hazir, sonra json beklemesi", once[0] + " -> " + sonra[0] + "/" + sonra[1],
					once[0] == 0 && sonra[1] == fitilToplam && sonra[0] > fitilToplam - 10);
			temizle();

			// Gerçek yol 2: Malphite'in kalkanı oluşur (hazır = 0), hasarla kırılınca yeniden oluşma beklemesi başlar
			hazirla("tas_dev");
			macta();
			s.runOnServer(sv -> {
				yaz(durum(sv).veri, "sonHasarTick", -10000);
			});
			int kalkan = bekle(40, sv -> oyuncu(sv).getAbsorptionAmount() > 0.1F);
			int[] kalkanli = s.computeOnServer(sv -> durum(sv).sampiyon.pasifBeklemesi(oyuncu(sv), durum(sv)));
			kontrol("Malphite: kalkan olustu, bekleme yok", kalkan + " / " + kalkanli[0], kalkan >= 0 && kalkanli[0] == 0);
			int vuran = kukla(0, 2.5);
			String vurus = s.computeOnServer(sv -> {
				float emilim = oyuncu(sv).getAbsorptionAmount();
				com.kuzencraft.sampiyonlar.stat.Hasar.birimden((net.minecraft.world.entity.Mob) kuklaVarlik(sv, vuran), oyuncu(sv),
						st(sv).maxCan() * 0.4, true);
				return emilim + " -> " + oyuncu(sv).getAbsorptionAmount();
			});
			satir("Malphite kalkani (emilim): " + vurus);
			c.waitTicks(1);
			int[] kirik = s.computeOnServer(sv -> durum(sv).sampiyon.pasifBeklemesi(oyuncu(sv), durum(sv)));
			Set<Long> tasToplam = dizi("tas_dev", "bekleme");
			kontrol("Malphite: kalkan kirilinca yeniden olusma beklemesi (json kademesi)", kirik[0] + "/" + kirik[1] + " " + tasToplam,
					kirik[0] > 0 && tasToplam.contains((long) kirik[1]) && kirik[0] > kirik[1] - 10);

			// Sion: Ölüm Atılışı yalnız zombi hâlinde
			hazirla("olumsuz_komutan");
			String sion = s.computeOnServer(sv -> {
				PlayerState d = durum(sv);
				ServerPlayer p = oyuncu(sv);
				yaz(d.veri, "atilmaHazir", p.level().getGameTime() + ILERI);
				int[] canli = d.sampiyon.pasifBeklemesi(p, d);
				yaz(d.veri, "zombi", true);
				int[] z = d.sampiyon.pasifBeklemesi(p, d);
				yaz(d.veri, "zombi", false);
				yaz(d.veri, "atilmaHazir", 0L);
				return canli[0] + "|" + z[0] + "|" + z[1];
			});
			String[] sp = sion.split("\\|");
			long sionToplam = tek("olumsuz_komutan", "atilmaBekleme").iterator().next();
			kontrol("Sion: canliyken 0, zombiyken atilma beklemesi (json)", sion,
					sp[0].equals("0") && Integer.parseInt(sp[1]) == ILERI && Long.parseLong(sp[2]) == sionToplam);

			s.runOnServer(sv -> AbilityManager.sampiyonSec(oyuncu(sv), null));
			c.waitTicks(8);
			int kalan = c.computeOnClient(mc -> SampiyonlarClient.stat.pasifKalan());
			kontrol("sampiyon birakilinca pasif beklemesi 0", kalan, kalan == 0);
			s.runOnServer(sv -> Takimlar.katil(oyuncu(sv), null));
		}
		bitir("Pasif beklemeleri");
	}

	/** Şampiyonun Veri nesnesindeki sayaç alanını yazar (alan türüne göre: long, int, boolean). */
	private static void yaz(Object veri, String ad, Object deger) {
		try {
			Field f = veri.getClass().getDeclaredField(ad);
			f.setAccessible(true);
			if (f.getType() == long.class) f.setLong(veri, ((Number) deger).longValue());
			else if (f.getType() == int.class) f.setInt(veri, ((Number) deger).intValue());
			else f.set(veri, deger);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(ad, e);
		}
	}

	/** İstemcide bu toplamla bekleme gelene dek (en çok 20 tick) bekler. @return {kalan, toplam} */
	private int[] istemciBekle(int toplam) {
		int[] v = {0, 0};
		for (int t = 0; t < 20; t++) {
			c.waitTick();
			v = c.computeOnClient(mc -> new int[] {SampiyonlarClient.stat.pasifKalan(), SampiyonlarClient.stat.pasifToplam()});
			if (v[1] == toplam && v[0] > 0) break;
		}
		return v;
	}

	private void macta() {
		c.runOnClient(mc -> {
			MacHud.durum = new MacPayload(com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN.ordinal(), 0, 600, 0, 0, 0, 0, 0, 0, 0, 0, -1, 100, 100);
			EsyaHud.durum = new EnvanterPayload(true, 500, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false,
					EnvanterPayload.Yavru.YOK, "");
		});
	}
}
