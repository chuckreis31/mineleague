package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 27 tur 4 (kullanıcı, 12.12.2026: "kulelerin, özellikle ikinci kulelerin menzili koridoru kapatmaya yetmiyor"; ARAM
 * ikinci turda düzeltildi, burada Sihirdar Vadisi): hazır SR haritasında her koridor kulesinin menzili kendi koridorunu kapatıyor
 * mu, iki nexus kulesi nexusa yaklaşan yolu kapatıyor mu.
 *
 * <p>Ölçüm (gerçek kural {@link Kule#menzilde}: şekil + kat + duvar): kulenin hizasında koridor ekseni (haritanın koridor çizgisi)
 * D, normali N. Her {@code s} (eksen boyunca, kuleden; + = rakibe doğru) için eksenden iki yana duvara (yürünmez sütun ya da 2+
 * blok basamak) kadar yürünen kesit koridordur; {@link #YAN} bloktan geniş kesit orman/üs ağzıdır, oradan dolaşmak LoL'de de var,
 * koridor sayılmaz (kesit {@link #YAN}'da kesilir). Koridorun vurulmayan hücrelerinden kulenin önünden arkasına (s = −S..+S)
 * bağlı bir yol varsa koridor açık: en geniş geçit = yol boyunca en dar yerdeki vurulmayan kesit (yaklaşık). Ayrıca kulenin
 * hizasında (s = 0) yürünür en, uzak kenarda vurulan s aralığı ve eksen boyunca önde menzil.
 *
 * <p>Gerçek hedef alma: oyuncu (mavi, maç katılımcısı) kırmızı kulelerin koridorunda birkaç noktaya ışınlanır, kule birkaç tick
 * içinde ona kilitleniyor mu ({@link Kule#hedef()}) ve ölçümün tahminiyle aynı mı bakılır. Kuşbakışı:
 * {@code build/run/clientGameTest/sr-kule-koridor.png} (yeşil = vurur, kırmızı = koridorda vurmaz, sarı = koridor çizgisi).
 *
 * <p>İnhibitör kulesi koridorun ucunda, üs meydanının ağzında durur: üs duvarının ucuyla kule dairesi arasından geçilip
 * inhibitörün yanına varılıyor mu ({@link #inhibOlc}; 13.12.2026'da LoL dairesiyle üç kulede 1-2,5 blokluk geçit vardı,
 * harita.json'da menzilBlok + serit ile kapandı). Nexus kuleleri nexusun yalnız önünü korur; nexus iki kule yıkılana dek dokunulmaz.
 */
@Katman(Katman.ORTA)
public class SrKuleKoridorTest extends TestTabani {
	/** Eksenden bir yana en çok bu kadar (blok) koridor sayılır; ötesi orman/üs ağzı. SR koridoru en geniş yerde ~24 blok. */
	private static final double YAN = 16;
	private static final double ADIM = 0.25;

	/** Bir kulenin ölçümü. */
	record Olcum(String takim, String koridor, String tur, double x, double z, double menzil, double lol, double en, double gecit,
			boolean kapali, double zorunlu, double onde, double kenarArka, double kenarOn, double hizaBosluk, double[] gecitNokta, String not) {
		String satir() {
			return String.format(Locale.ROOT, "%-7s %-4s %-9s (%6.1f,%6.1f) menzil %4.1f (%4.0f birim, LoL %4.1f) | hizada en %4.1f | gecit %4.1f%s | zorunlu %4.1f | onde %4.1f | uzak kenarda vurulur s %5.1f..%4.1f | hizada vurulmayan %4.1f %s",
					takim, koridor, tur, x, z, menzil, menzil / LolVeri.blok(1), lol, en, gecit, kapali ? " KAPALI" : " ACIK  ", zorunlu, onde, kenarArka, kenarOn,
					hizaBosluk, not);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null || System.getProperty("sampiyonlar.vadiUret") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			s.runCommand("vadi kur onay");
			int bekle = 0;
			while (s.computeOnServer(sv -> VadiHaritasi.kuruluyor()) && bekle < 20 * 60) {
				context.waitTicks(10);
				bekle += 10;
			}
			s.runOnServer(sv -> {
				VadiNoktalari.unut();
				ServerPlayer p = oyuncu(sv);
				Takimlar.katil(p, "mavi");
				satir("mac baslat: " + Mac.baslat(sv));
				com.kuzencraft.sampiyonlar.network.ModNetworking.sec(p, "kasif");
			});
			int yapiBekleme = bekle(20 * 30, sv -> Yapilar.hepsi().size() >= 22 && Mac.nexus("mavi") != null && Mac.nexus("kirmizi") != null);
			kontrol("kuleler ve nexuslar dogdu (tick)", yapiBekleme, yapiBekleme >= 0);
			context.waitTicks(20);
			context.runOnClient(mc -> mc.gui.setScreen(null));
			List<Olcum> olcumler = s.computeOnServer(sv -> olc(VadiBoyutu.seviye(sv), VadiNoktalari.get(sv)));
			for (Olcum o : olcumler) satir(o.satir());
			for (Olcum o : olcumler) {
				if (o.tur.equals("nexusKule")) continue;
				String ad = o.takim + " " + o.koridor + " " + o.tur;
				kontrol(ad + ": koridorun icinden menzile girmeden gecilemez (gecit blok)", o.gecit, o.kapali);
				// Kuleyi koridorun içinden geçen en az şu kadar blok menzilde yürür (ARAM köprüsünde LoL dairesiyle ~12 bloktu: yetmedi).
				// Taban ölçülenin biraz altı (13.12.2026: iç 16,3-17,9; şeritli inhibitör 22,3-24,3); dış ve şeritsiz inhibitör kulelerinde
				// koridor kapalı ama ince (2,4-14,5 blok): yalnız geçit denetlenir.
				double taban = o.tur.equals("ic") ? 15 : o.tur.equals("inhibKule") && o.menzil > o.lol + 0.01 ? 20 : 0;
				kontrol(ad + ": koridordan gecen menzilde yurumek zorunda (blok)", o.zorunlu, o.zorunlu >= taban);
			}
			// İnhibitör kulesinin ağzı: koridordan (kulenin 26-34 blok önü) inhibitörün yakın dövüş halkasına menzile girmeden varılmaz
			List<String> agizlar = s.computeOnServer(sv -> {
				List<String> l = new ArrayList<>();
				for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && y.tur() == VadiYapisi.Tur.INHIB_KULE)
					l.add(inhibOlc(VadiBoyutu.seviye(sv), VadiNoktalari.get(sv), k));
				return l;
			});
			for (String a : agizlar) {
				satir(a);
				kontrol(a.substring(0, a.indexOf(':')) + ": koridordan inhibitore menzile girmeden varilmaz", a, a.contains("inhibitor halkasi ulasilan 0/"));
			}
			for (String takim : new String[] {"mavi", "kirmizi"}) {
				String n = s.computeOnServer(sv -> nexusOlc(VadiBoyutu.seviye(sv), takim));
				satir(n);
				// Nexusun arkası ve yanları vurulmadan yakın dövüşe açık (13.12.2026: 43/96, 67/96 hücre); nexus iki nexus kulesi
				// yıkılana dek dokunulmaz (Yapilar.nexusAcik), değiştirilmedi. Bekçi: ön yayın (rakip nexusa bakan ±60°) yarısından çoğu vurulur.
				java.util.regex.Matcher m = java.util.regex.Pattern.compile("on yay vurulur (\\d+)/(\\d+)").matcher(n);
				boolean bulundu = m.find();
				kontrol(takim + " nexus kuleleri: nexusun on yayinin yarisindan cogu menzilde", n,
						bulundu && Integer.parseInt(m.group(1)) * 2 > Integer.parseInt(m.group(2)));
			}
			gercekHedef(olcumler);
			s.runOnServer(sv -> {
				Mac.iptal(sv);
				Takimlar.katil(oyuncu(sv), null);
			});
			context.waitTicks(10);
		}
		bitir("SR kule koridoru");
	}

	/** Koridor çizgisinde kuleye en yakın nokta, doğrultu (rakibe doğru) ve normal. */
	private record Eksen(Vec3 p, Vec3 d, Vec3 n) {
		Vec3 nokta(double s, double t) {
			return new Vec3(p.x + d.x * s + n.x * t, 0, p.z + d.z * s + n.z * t);
		}
	}

	private static Eksen eksen(Kule k, List<Vec3> kor) {
		double en = Double.MAX_VALUE;
		Vec3 p = null, d = null;
		for (int t = 0; t + 1 < kor.size(); t++) {
			Vec3 a = kor.get(t), b = kor.get(t + 1);
			double vx = b.x - a.x, vz = b.z - a.z, l2 = vx * vx + vz * vz;
			double u = l2 == 0 ? 0 : Math.max(0, Math.min(1, ((k.getX() - a.x) * vx + (k.getZ() - a.z) * vz) / l2));
			Vec3 q = new Vec3(a.x + vx * u, 0, a.z + vz * u);
			double m = Math.hypot(q.x - k.getX(), q.z - k.getZ());
			if (m < en) {
				en = m;
				p = q;
				d = new Vec3(vx, 0, vz).normalize();
			}
		}
		if (!k.takim().equals("mavi")) d = d.scale(-1); // koridor çizgisi maviden kırmızıya; kırmızının önü maviye doğru
		return new Eksen(p, d, new Vec3(-d.z, 0, d.x));
	}

	/**
	 * Oyuncunun (0,6 × 1,8 blok) bu noktada durabildiği ayak yüksekliği ya da {@link Double#NaN}: sütunun zemini
	 * (MOTION_BLOCKING_NO_LEAVES; halı gibi ince blok üstü dahil) kuleden en çok 3 blok farklı ve gövde (ayaktan 0,6 yukarısı)
	 * hiçbir bloğa değmiyor (duvarın dibinde merkez duvardan 0,3 içeride durabilir).
	 */
	private static double ayak(ServerLevel level, double x, double z, int taban) {
		int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
		level.getChunk(bx >> 4, bz >> 4);
		int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
		if (Math.abs(gy - taban) > 3) return Double.NaN;
		BlockPos p = new BlockPos(bx, gy, bz);
		var alt = level.getBlockState(p).getCollisionShape(level, p);
		double y = gy + (alt.isEmpty() ? 0 : alt.max(net.minecraft.core.Direction.Axis.Y));
		if (y - gy > 0.6) return Double.NaN;
		// gövde ayaktan 0,6 yukarıdan (oyuncu 0,6'lık basamağı, halıyı, yarım levhayı kendiliğinden çıkar)
		return level.noCollision(new net.minecraft.world.phys.AABB(x - 0.3, y + 0.6, z - 0.3, x + 0.3, y + 1.8, z + 0.3)) ? y : Double.NaN;
	}

	/**
	 * Kesitin bir yanı: {@code t0}'dan duvara (yürünmez ya da 1 bloktan yüksek basamak) ya da {@link #YAN}'a kadar son t.
	 * Kulenin kaidesi (merkezden {@code kaide} blok) duvar sayılmaz: kesit kaidenin öbür yanında sürer.
	 */
	private static double kenar(ServerLevel level, Eksen e, double s, double t0, int taban, int yon, Kule k, double kaide) {
		return kenar(level, e, s, t0, taban, yon, k, kaide, YAN);
	}

	private static double kenar(ServerLevel level, Eksen e, double s, double t0, int taban, int yon, Kule k, double kaide, double sinir) {
		Vec3 q = e.nokta(s, t0);
		double onceki = ayak(level, q.x, q.z, taban);
		double t = t0, son = t0;
		while (Math.abs(t + yon * ADIM) <= sinir) {
			Vec3 r = e.nokta(s, t + yon * ADIM);
			double z = ayak(level, r.x, r.z, taban);
			if (Double.isNaN(z)) {
				if (k == null || Math.hypot(r.x - k.getX(), r.z - k.getZ()) > kaide) break;
				t += yon * ADIM; // kaidenin içi
				continue;
			}
			if (Math.abs(z - onceki) > 1.01) break;
			onceki = z;
			t += yon * ADIM;
			son = t;
		}
		return son;
	}

	/** {@link Kule#menzilde} oyuncu genişliğiyle (kenar 0,3) bu noktada. */
	private static boolean vurur(Kule k, ArmorStand kukla, double x, double y, double z) {
		kukla.setPos(x, y, z);
		return k.sekilIcinde(x, z, 0.3) && Math.abs(y - k.getY()) < 10 && k.duvarYok(kukla);
	}

	private List<Olcum> olc(ServerLevel level, VadiNoktalari n) {
		List<Olcum> l = new ArrayList<>();
		ArmorStand kukla = new ArmorStand(level, 0, 0, 0);
		var cer = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().cerceve();
		int X0 = cer.minX(), Z0 = cer.minZ(), w = cer.maxX() + 1 - X0, h = cer.maxZ() + 1 - Z0, O = 3;
		int[] renk = new int[w * h];
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < h; j++) {
				int x = X0 + i, z = Z0 + j;
				level.getChunk(x >> 4, z >> 4);
				int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
				var st = level.getBlockState(bp.set(x, y, z));
				int cc = st.isAir() ? 0 : st.getMapColor(level, bp).col;
				renk[i * h + j] = ((cc >> 16 & 255) * 2 / 5) << 16 | ((cc >> 8 & 255) * 2 / 5) << 8 | (cc & 255) * 2 / 5;
			}
		}
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || y.tur() == VadiYapisi.Tur.NEXUS_KULE) continue;
			int taban = (int) Math.floor(k.getY());
			Eksen e = eksen(k, n.koridor(k.koridor));
			double r = k.menzil(), S = Math.ceil(r + 3);
			double kayma = (k.getX() - e.p.x) * e.n.x + (k.getZ() - e.p.z) * e.n.z; // kulenin eksene göre yanı
			int ns = (int) Math.round(2 * S / ADIM) + 1, nt = (int) Math.round(2 * YAN / ADIM) + 1;
			// hucre[i][j]: 0 = koridor dışı, 1 = koridor ve vurulur, 2 = koridor ve vurulmaz
			byte[][] hucre = new byte[ns][nt];
			double[][] kenarlar = new double[ns][2];
			double hizaEn = 0;
			for (int i = 0; i < ns; i++) {
				double s = -S + i * ADIM;
				// eksen hücresi yürünmezse (kule kaidesi, kaya) en yakın yürünür t'den başla
				double t0 = Double.NaN;
				for (double dt = 0; dt <= 8 && Double.isNaN(t0); dt += ADIM) {
					for (double sg : new double[] {1, -1}) {
						Vec3 q = e.nokta(s, sg * dt);
						if (Double.isNaN(t0) && !Double.isNaN(ayak(level, q.x, q.z, taban))
								&& Math.hypot(q.x - k.getX(), q.z - k.getZ()) > y.tur().genislik / 2.0 + 0.5) t0 = sg * dt;
					}
				}
				if (Double.isNaN(t0)) {
					kenarlar[i] = new double[] {Double.NaN, Double.NaN};
					continue;
				}
				double kaide = y.tur().genislik / 2.0 + 1.5;
				double alt = kenar(level, e, s, t0, taban, -1, k, kaide), ust = kenar(level, e, s, t0, taban, 1, k, kaide);
				// Kule kaidesi kesiti ikiye böler: kaidenin öbür yanındaki koridor da sayılır
				kenarlar[i] = new double[] {alt, ust};
				for (int j = 0; j < nt; j++) {
					double t = -YAN + j * ADIM;
					if (t < alt - 1.0E-6 || t > ust + 1.0E-6) continue;
					Vec3 q = e.nokta(s, t);
					double gy = ayak(level, q.x, q.z, taban);
					if (Double.isNaN(gy)) continue;
					hucre[i][j] = (byte) (vurur(k, kukla, q.x, gy, q.z) ? 1 : 2);
					int ix = (int) Math.floor(q.x) - X0, iz = (int) Math.floor(q.z) - Z0;
					if (ix >= 0 && ix < w && iz >= 0 && iz < h) renk[ix * h + iz] = hucre[i][j] == 1 ? 0x30C040 : 0xE03030;
				}
				if (Math.abs(s) < 1.0E-6) { // yürünen en (kule kaidesi hariç): oyuncu merkezlerinin aralığı + oyuncu genişliği
					int say = 0;
					for (int j = 0; j < nt; j++) if (hucre[i][j] != 0) say++;
					hizaEn = say == 0 ? 0 : (say - 1) * ADIM + 0.6;
				}
			}
			// 2B bölge: kesitlerden (eksene bağlı) başlayıp yürünür komşulara (1 bloktan yüksek basamak yok) yayılır; kesit kule
			// kaidesinde ya da inhibitörün üstünde cebe düşse de koridor kopmaz. |t| ≤ YAN: orman/üs ağzının ötesi sayılmaz.
			double[][] ay = new double[ns][nt];
			for (int i = 0; i < ns; i++) for (int j = 0; j < nt; j++) {
				Vec3 p = e.nokta(-S + i * ADIM, -YAN + j * ADIM);
				ay[i][j] = ayak(level, p.x, p.z, taban);
			}
			ArrayDeque<int[]> yay = new ArrayDeque<>();
			for (int i = 0; i < ns; i++) for (int j = 0; j < nt; j++) if (hucre[i][j] != 0) yay.add(new int[] {i, j});
			while (!yay.isEmpty()) {
				int[] a = yay.poll();
				for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
					int bi = a[0] + di, bj = a[1] + dj;
					if (bi < 0 || bj < 0 || bi >= ns || bj >= nt || hucre[bi][bj] != 0 || Double.isNaN(ay[bi][bj])
							|| Math.abs(ay[bi][bj] - ay[a[0]][a[1]]) > 1.01) continue;
					Vec3 p = e.nokta(-S + bi * ADIM, -YAN + bj * ADIM);
					hucre[bi][bj] = (byte) (vurur(k, kukla, p.x, ay[bi][bj], p.z) ? 1 : 2);
					int ix = (int) Math.floor(p.x) - X0, iz = (int) Math.floor(p.z) - Z0;
					if (ix >= 0 && ix < w && iz >= 0 && iz < h) renk[ix * h + iz] = hucre[bi][bj] == 1 ? 0x30C040 : 0xE03030;
					yay.add(new int[] {bi, bj});
				}
			}
			// Vurulmayan koridor hücrelerinden önden (s = −S) arkaya (s = +S) yol var mı (8 komşu)?
			boolean[][] gor = new boolean[ns][nt];
			ArrayDeque<int[]> q = new ArrayDeque<>();
			for (int j = 0; j < nt; j++) if (hucre[0][j] == 2) {
				gor[0][j] = true;
				q.add(new int[] {0, j});
			}
			boolean acik = false;
			while (!q.isEmpty()) {
				int[] a = q.poll();
				if (a[0] == ns - 1) acik = true;
				for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
					int bi = a[0] + di, bj = a[1] + dj;
					if (bi < 0 || bj < 0 || bi >= ns || bj >= nt || gor[bi][bj] || hucre[bi][bj] != 2) continue;
					gor[bi][bj] = true;
					q.add(new int[] {bi, bj});
				}
			}
			// Arkadan (s = +S) da ulaşılan vurulmayan hücreler: ikisinin kesişimi geçidin kendisi
			boolean[][] ileri = new boolean[ns][nt];
			for (int j = 0; j < nt; j++) if (hucre[ns - 1][j] == 2) {
				ileri[ns - 1][j] = true;
				q.add(new int[] {ns - 1, j});
			}
			while (!q.isEmpty()) {
				int[] a = q.poll();
				for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
					int bi = a[0] + di, bj = a[1] + dj;
					if (bi < 0 || bj < 0 || bi >= ns || bj >= nt || ileri[bi][bj] || hucre[bi][bj] != 2) continue;
					ileri[bi][bj] = true;
					q.add(new int[] {bi, bj});
				}
			}
			double zorunlu = zorunluYol(hucre);
			double gecit = 0;
			if (acik) {
				gecit = Double.MAX_VALUE;
				for (int i = 0; i < ns; i++) {
					int enUzun = 0, run = 0;
					for (int j = 0; j < nt; j++) {
						run = gor[i][j] && ileri[i][j] ? run + 1 : 0;
						enUzun = Math.max(enUzun, run);
					}
					gecit = Math.min(gecit, enUzun * ADIM);
				}
			}
			// Hizada (s = 0) vurulmayan koridor
			int hi = (int) Math.round(S / ADIM), hizaBos = 0;
			for (int j = 0; j < nt; j++) if (hucre[hi][j] == 2) hizaBos++;
			// Uzak kenar (kulenin karşı yanı): kenar hücresi vuruluyor mu, kuleden s aralığı
			double kenarArka = Double.NaN, kenarOn = Double.NaN;
			for (int i = 0; i < ns; i++) {
				if (Double.isNaN(kenarlar[i][0])) continue;
				double t = kayma >= 0 ? kenarlar[i][0] : kenarlar[i][1]; // duvarın dibindeki oyuncu
				int j = (int) Math.round((t + YAN) / ADIM);
				if (j < 0 || j >= nt || hucre[i][j] != 1) continue;
				double sv = -S + i * ADIM;
				if (Double.isNaN(kenarArka) || sv < kenarArka) kenarArka = sv;
				if (Double.isNaN(kenarOn) || sv > kenarOn) kenarOn = sv;
			}
			double onde = k.menzilSiniri(e.d.x, e.d.z);
			StringBuilder dok = new StringBuilder();
			// Geçit noktası (açıksa): kulenin hizasına en yakın sıradaki vurulmayan, yola bağlı hücre (gerçek hedef sınaması için)
			double[] gecitNokta = null;
			for (int d = 0; d < ns && gecitNokta == null && acik; d++) {
				for (int i : new int[] {hi - d, hi + d}) {
					if (i < 0 || i >= ns || gecitNokta != null) continue;
					for (int j = 0; j < nt; j++) if (gor[i][j] && ileri[i][j]) {
						Vec3 p = e.nokta(-S + i * ADIM, -YAN + j * ADIM);
						gecitNokta = new double[] {p.x, ay[i][j], p.z};
						break;
					}
				}
			}
			// Kulenin hizasında yürünür tam en (sınırsız, eksenden 40 bloğa dek; kaide hariç)
			double kaideH = y.tur().genislik / 2.0 + 1.5;
			double tamAlt = kenar(level, e, 0, 0, taban, -1, k, kaideH, 40), tamUst = kenar(level, e, 0, 0, taban, 1, k, kaideH, 40);
			for (int i = 0; i < ns; i++) if (Double.isNaN(kenarlar[i][0])) dok.append(String.format(Locale.ROOT, " [s %.2f kesit yok]", -S + i * ADIM));
			String not = String.format(Locale.ROOT, "[eksen aci %.1f, kule eksenden %.1f, serit %s, hizada kenarlar kuleye gore %.1f..%.1f (40 sinirli)]%s",
					Math.toDegrees(Math.atan2(e.d.z, e.d.x)), kayma, k.seritli() ? "var" : "yok", tamAlt - kayma, tamUst - kayma, dok);
			l.add(new Olcum(k.takim(), k.koridor, y.tur().id, k.getX(), k.getZ(), r, Kule.lolMenzili(), hizaEn, gecit, !acik, zorunlu, onde,
					Double.isNaN(kenarArka) ? 0 : kenarArka, Double.isNaN(kenarOn) ? 0 : kenarOn, hizaBos * ADIM, gecitNokta, not));
		}
		BufferedImage im = new BufferedImage(w * O, h * O, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < w; i++) for (int j = 0; j < h; j++) for (int a = 0; a < O; a++) for (int b = 0; b < O; b++) im.setRGB(i * O + a, j * O + b, renk[i * h + j]);
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) {
			List<Vec3> kor = n.koridor(ad);
			for (int t = 0; t + 1 < kor.size(); t++) {
				Vec3 a = kor.get(t), b = kor.get(t + 1);
				int adim = (int) (a.distanceTo(b) * O) + 1;
				for (int u = 0; u <= adim; u++) {
					double px = (a.x + (b.x - a.x) * u / adim - X0) * O, pz = (a.z + (b.z - a.z) * u / adim - Z0) * O;
					if (px >= 0 && px < w * O && pz >= 0 && pz < h * O) im.setRGB((int) px, (int) pz, 0xFFFF40);
				}
			}
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File("sr-kule-koridor.png"));
		} catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
		return l;
	}

	/**
	 * Koridorun önünden (s = −S) arkasına (s = +S) giden yollar içinde menzilde (vurulan hücrede) yürünen yolu en kısa olanın
	 * menzildeki uzunluğu (blok; 8 komşu, adım 0,5 / 0,71). ARAM köprüsünde LoL'ün düz dairesiyle kenardan geçen ~12 blok
	 * yürüyordu (kullanıcı: "koridoru kapatmaya yetmiyor"); düzeltmeden sonra ~25.
	 */
	private static double zorunluYol(byte[][] hucre) {
		int ns = hucre.length, nt = hucre[0].length;
		double[][] mes = new double[ns][nt];
		for (double[] sat : mes) java.util.Arrays.fill(sat, Double.MAX_VALUE);
		java.util.PriorityQueue<double[]> q = new java.util.PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
		for (int j = 0; j < nt; j++) if (hucre[0][j] != 0) {
			mes[0][j] = hucre[0][j] == 1 ? ADIM : 0;
			q.add(new double[] {mes[0][j], 0, j});
		}
		while (!q.isEmpty()) {
			double[] a = q.poll();
			int i = (int) a[1], j = (int) a[2];
			if (a[0] > mes[i][j]) continue;
			if (i == ns - 1) return a[0];
			for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
				int bi = i + di, bj = j + dj;
				if ((di | dj) == 0 || bi < 0 || bj < 0 || bi >= ns || bj >= nt || hucre[bi][bj] == 0) continue;
				double m = a[0] + (hucre[bi][bj] == 1 ? ADIM * (di != 0 && dj != 0 ? Math.sqrt(2) : 1) : 0);
				if (m < mes[bi][bj]) {
					mes[bi][bj] = m;
					q.add(new double[] {m, bi, bj});
				}
			}
		}
		return Double.POSITIVE_INFINITY; // koridor kesik (ölçüm hatası)
	}

	/**
	 * İnhibitör kulesinin ağzı: koridorda kulenin 26–34 blok önünden (|yan| ≤ 16) başlayıp takımın inhibitör ve nexus kulelerinin
	 * menziline girmeden (0,5 blokluk ızgara, 1 bloktan yüksek basamak yok) nereye yürünür? İnhibitörün yakın dövüş halkasına ve
	 * kulenin arkasına (üs tarafı, kuleden 8 blok geride) ulaşılıyor mu. Resim: sr-inhib-<takim>-<koridor>.png.
	 */
	private static String inhibOlc(ServerLevel level, VadiNoktalari nk, Kule k) {
		ArmorStand kukla = new ArmorStand(level, 0, 0, 0);
		List<Kule> kuleler = new ArrayList<>();
		VadiYapisi inhib = null;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!k.takim().equals(y.takim())) continue;
			if (y instanceof Kule kk && (y.tur() == VadiYapisi.Tur.INHIB_KULE || y.tur() == VadiYapisi.Tur.NEXUS_KULE)) kuleler.add(kk);
			if (y.tur() == VadiYapisi.Tur.INHIBITOR && java.util.Objects.equals(y.koridor, k.koridor)) inhib = y;
		}
		Eksen e = eksen(k, nk.koridor(k.koridor));
		int taban = (int) Math.floor(k.getY());
		double R = 48, A = 0.5;
		int n = (int) (2 * R / A) + 1;
		double x0 = k.getX() - R, z0 = k.getZ() - R;
		double[][] ay = new double[n][n];
		byte[][] h = new byte[n][n];
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = x0 + i * A, z = z0 + j * A;
			ay[i][j] = ayak(level, x, z, taban);
			if (Double.isNaN(ay[i][j])) continue;
			boolean vur = false;
			for (Kule kk : kuleler) vur = vur || vurur(kk, kukla, x, ay[i][j], z);
			h[i][j] = (byte) (vur ? 1 : 2);
		}
		boolean[][] gor = new boolean[n][n];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = x0 + i * A, z = z0 + j * A;
			double sv = (x - e.p.x) * e.d.x + (z - e.p.z) * e.d.z, tv = (x - e.p.x) * e.n.x + (z - e.p.z) * e.n.z;
			if (h[i][j] == 2 && sv >= 26 && sv <= 34 && Math.abs(tv) <= 16) {
				gor[i][j] = true;
				q.add(new int[] {i, j});
			}
		}
		int kaynak = q.size();
		while (!q.isEmpty()) {
			int[] a = q.poll();
			for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
				int bi = a[0] + di, bj = a[1] + dj;
				if (bi < 0 || bj < 0 || bi >= n || bj >= n || gor[bi][bj] || h[bi][bj] != 2 || Math.abs(ay[bi][bj] - ay[a[0]][a[1]]) > 1.01) continue;
				gor[bi][bj] = true;
				q.add(new int[] {bi, bj});
			}
		}
		// Kapatan en küçük menzil (bu kulenin şekli değişirse; öbür kuleler aynı): tam daire ve kuleye göre ±16 şerit
		double kayma = (k.getX() - e.p.x) * e.n.x + (k.getZ() - e.p.z) * e.n.z;
		String gerekli = String.format(Locale.ROOT, " | kapatan menzil: daire %.1f, serit(%.1f; %.1f..%.1f) %.1f", enKucukMenzil(level, kukla, k, kuleler, e, inhib, ay, x0, z0, A, null),
				Math.toDegrees(Math.atan2(e.d.z, e.d.x)), -16 - kayma, 16 - kayma, enKucukMenzil(level, kukla, k, kuleler, e, inhib, ay, x0, z0, A, new double[] {-16, 16}));
		int halka = 0, halkaUlas = 0, arka = 0, arkaUlas = 0;
		double ix = inhib == null ? Double.NaN : inhib.getX(), iz = inhib == null ? Double.NaN : inhib.getZ();
		double yakin = inhib == null ? 0 : inhib.getBbWidth() / 2 + 2.5;
		double enYakin = Double.MAX_VALUE;
		BufferedImage im = new BufferedImage(n * 2, n * 2, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = x0 + i * A, z = z0 + j * A;
			double sv = (x - e.p.x) * e.d.x + (z - e.p.z) * e.d.z;
			boolean hal = inhib != null && Math.hypot(x - ix, z - iz) <= yakin && Math.hypot(x - ix, z - iz) > inhib.getBbWidth() / 2;
			if (h[i][j] != 0 && hal) {
				halka++;
				if (gor[i][j]) halkaUlas++;
			}
			if (h[i][j] != 0 && sv < -8) {
				arka++;
				if (gor[i][j]) arkaUlas++;
			}
			if (gor[i][j]) enYakin = Math.min(enYakin, Math.hypot(x - k.getX(), z - k.getZ()));
			int rk = h[i][j] == 0 ? 0x181818 : h[i][j] == 1 ? 0x30A040 : gor[i][j] ? 0xFF4040 : 0x806060;
			if (hal) rk = h[i][j] == 0 ? 0x2040A0 : gor[i][j] ? 0xFFFF40 : 0x4080FF;
			for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) im.setRGB(i * 2 + a, j * 2 + b, rk);
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File("sr-inhib-" + k.takim() + "-" + k.koridor + ".png"));
		} catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
		return String.format(Locale.ROOT, "%s %s inhib agzi: kaynak %d hucre, inhibitor halkasi ulasilan %d/%d, kulenin 8+ blok arkasi ulasilan %d/%d, "
				+ "vurulmadan kuleye en yakin %.1f blok%s", k.takim(), k.koridor, kaynak, halkaUlas, halka, arkaUlas, arka, enYakin, gerekli);
	}

	/** inhibOlc'nin yürüyüşünü bu kulenin menzili R (şerit verilirse eksene göre yan aralığında R, dışında LoL) iken koşar; kapatan en küçük R. */
	private static double enKucukMenzil(ServerLevel level, ArmorStand kukla, Kule k, List<Kule> kuleler, Eksen e, VadiYapisi inhib, double[][] ay,
			double x0, double z0, double A, double[] serit) {
		int n = ay.length;
		boolean[][] diger = new boolean[n][n], duvarsiz = new boolean[n][n];
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			if (Double.isNaN(ay[i][j])) continue;
			double x = x0 + i * A, z = z0 + j * A;
			for (Kule kk : kuleler) if (kk != k) diger[i][j] = diger[i][j] || vurur(kk, kukla, x, ay[i][j], z);
			if (Math.hypot(x - k.getX(), z - k.getZ()) < 30) {
				kukla.setPos(x, ay[i][j], z);
				duvarsiz[i][j] = Math.abs(ay[i][j] - k.getY()) < 10 && k.duvarYok(kukla);
			}
		}
		double alt = 13.0, ust = 30.0;
		if (!kapanir(k, e, inhib, ay, diger, duvarsiz, x0, z0, A, serit, ust)) return Double.POSITIVE_INFINITY;
		while (ust - alt > 0.05) {
			double m = (alt + ust) / 2;
			if (kapanir(k, e, inhib, ay, diger, duvarsiz, x0, z0, A, serit, m)) ust = m;
			else alt = m;
		}
		return ust;
	}

	private static boolean kapanir(Kule k, Eksen e, VadiYapisi inhib, double[][] ay, boolean[][] diger, boolean[][] duvarsiz, double x0, double z0, double A,
			double[] serit, double R) {
		int n = ay.length;
		double kisa = Kule.lolMenzili();
		double kayma = (k.getX() - e.p.x) * e.n.x + (k.getZ() - e.p.z) * e.n.z;
		byte[][] h = new byte[n][n];
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			if (Double.isNaN(ay[i][j])) continue;
			double x = x0 + i * A, z = z0 + j * A, dx = x - k.getX(), dz = z - k.getZ(), d = Math.hypot(dx, dz);
			double sinir = R;
			if (serit != null && d > 1.0E-6) {
				double v = (dx * e.n.x + dz * e.n.z) / d; // birim doğrultunun normal bileşeni
				double ss = v > 1.0E-6 ? (serit[1] - kayma) / v : v < -1.0E-6 ? (serit[0] - kayma) / v : Double.MAX_VALUE;
				sinir = Math.max(kisa, Math.min(R, ss));
			}
			boolean vur = diger[i][j] || duvarsiz[i][j] && d - 0.3 <= sinir;
			h[i][j] = (byte) (vur ? 1 : 2);
		}
		boolean[][] gor = new boolean[n][n];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = x0 + i * A, z = z0 + j * A;
			double sv = (x - e.p.x) * e.d.x + (z - e.p.z) * e.d.z, tv = (x - e.p.x) * e.n.x + (z - e.p.z) * e.n.z;
			if (h[i][j] == 2 && sv >= 26 && sv <= 34 && Math.abs(tv) <= 16) {
				gor[i][j] = true;
				q.add(new int[] {i, j});
			}
		}
		while (!q.isEmpty()) {
			int[] a = q.poll();
			double x = x0 + a[0] * A, z = z0 + a[1] * A;
			double sv = (x - e.p.x) * e.d.x + (z - e.p.z) * e.d.z;
			if (sv < -8) return false;
			if (inhib != null && Math.hypot(x - inhib.getX(), z - inhib.getZ()) <= inhib.getBbWidth() / 2 + 2.5) return false;
			for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
				int bi = a[0] + di, bj = a[1] + dj;
				if (bi < 0 || bj < 0 || bi >= n || bj >= n || gor[bi][bj] || h[bi][bj] != 2 || Math.abs(ay[bi][bj] - ay[a[0]][a[1]]) > 1.01) continue;
				gor[bi][bj] = true;
				q.add(new int[] {bi, bj});
			}
		}
		return true;
	}

	/**
	 * İki nexus kulesi: nexusun çevresi (30 blok) yürünür hücreleri; üs ağzından (30 blok halkası) vurulmayan hücrelerden
	 * nexusa yakın dövüş mesafesine (nexus kenarından 2,5 blok) ve LoL'ün 550 birimlik menziline (nişancı) ulaşılabiliyor mu.
	 */
	private static String nexusOlc(ServerLevel level, String takim) {
		Nexus nx = Mac.nexus(takim);
		List<Kule> kuleler = new ArrayList<>();
		for (VadiYapisi y : Yapilar.hepsi()) if (y instanceof Kule k && y.tur() == VadiYapisi.Tur.NEXUS_KULE && k.takim().equals(takim)) kuleler.add(k);
		ArmorStand kukla = new ArmorStand(level, 0, 0, 0);
		int R = 60, taban = (int) Math.floor(nx.getY());
		double cx = nx.getX(), cz = nx.getZ(), yari = nx.getBbWidth() / 2;
		double yakin = yari + 2.5, uzak = yari + LolVeri.blok(550);
		int n = 2 * R + 1;
		byte[][] h = new byte[n][n]; // 0 yürünmez, 1 vurulur, 2 vurulmaz
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = Math.floor(cx) - R + i + 0.5, z = Math.floor(cz) - R + j + 0.5;
			double d = Math.hypot(x - cx, z - cz);
			if (d > R || d < yari + 0.3) continue;
			double gy = ayak(level, x, z, taban);
			if (Double.isNaN(gy)) continue;
			boolean vur = false;
			for (Kule k : kuleler) vur |= vurur(k, kukla, x, gy, z);
			h[i][j] = (byte) (vur ? 1 : 2);
		}
		boolean[][] gor = new boolean[n][n];
		ArrayDeque<int[]> q = new ArrayDeque<>();
		// Rakip üsse inhibitörlerin yanından girer (inhibitör kulesi düşmüş sayılır: yalnız nexus kuleleri)
		List<double[]> kapilar = new ArrayList<>();
		for (VadiYapisi y : Yapilar.hepsi()) if (y.tur() == VadiYapisi.Tur.INHIBITOR && y.takim().equals(takim)) kapilar.add(new double[] {y.getX(), y.getZ()});
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double x = Math.floor(cx) - R + i + 0.5, z = Math.floor(cz) - R + j + 0.5;
			boolean kapi = false;
			for (double[] kp : kapilar) kapi |= Math.hypot(x - kp[0], z - kp[1]) <= 5;
			if (kapi && h[i][j] == 2) {
				gor[i][j] = true;
				q.add(new int[] {i, j});
			}
		}
		while (!q.isEmpty()) {
			int[] a = q.poll();
			for (int di = -1; di <= 1; di++) for (int dj = -1; dj <= 1; dj++) {
				int bi = a[0] + di, bj = a[1] + dj;
				if (bi < 0 || bj < 0 || bi >= n || bj >= n || gor[bi][bj] || h[bi][bj] != 2) continue;
				gor[bi][bj] = true;
				q.add(new int[] {bi, bj});
			}
		}
		int yakinTop = 0, yakinVur = 0, yakinUlas = 0, uzakTop = 0, uzakVur = 0, uzakUlas = 0, onTop = 0, onVur = 0;
		Nexus rakip = Mac.nexus(takim.equals("mavi") ? "kirmizi" : "mavi");
		double ox = rakip.getX() - cx, oz = rakip.getZ() - cz, ol = Math.hypot(ox, oz);
		StringBuilder ornek = new StringBuilder();
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			if (h[i][j] == 0) continue;
			double x = Math.floor(cx) - R + i + 0.5, z = Math.floor(cz) - R + j + 0.5, d = Math.hypot(x - cx, z - cz);
			// Ön yay: rakip nexusa bakan ±60° (iki nexus kulesinin arasındaki yüz)
			if (d <= yakin && ((x - cx) * ox + (z - cz) * oz) / (d * ol) >= 0.5) {
				onTop++;
				if (h[i][j] == 1) onVur++;
			}
			if (d <= yakin) {
				yakinTop++;
				if (h[i][j] == 1) yakinVur++;
				if (gor[i][j]) {
					yakinUlas++;
					if (ornek.length() < 80) ornek.append(String.format(Locale.ROOT, " (%.1f,%.1f)", x, z));
				}
			}
			if (d <= uzak) {
				uzakTop++;
				if (h[i][j] == 1) uzakVur++;
				if (gor[i][j]) uzakUlas++;
			}
		}
		int kapiHucre = 0;
		BufferedImage im = new BufferedImage(n * 4, n * 4, BufferedImage.TYPE_INT_RGB);
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
			double d = Math.hypot(i - R + 0.5 - (cx - Math.floor(cx)), j - R + 0.5 - (cz - Math.floor(cz)));
			int rk = h[i][j] == 0 ? 0x202020 : h[i][j] == 1 ? 0x30A040 : gor[i][j] ? 0xFF4040 : 0x804040;
			if (h[i][j] != 0 && d <= yakin) rk = h[i][j] == 1 ? 0x60FF80 : gor[i][j] ? 0xFFFF40 : 0xA0A040;
			if (d < yari) rk = 0x4060FF;
			for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) im.setRGB(i * 4 + a, j * 4 + b, rk);
		}
		for (double[] kp : kapilar) {
			int i = (int) Math.floor(kp[0] - Math.floor(cx) + R), j = (int) Math.floor(kp[1] - Math.floor(cz) + R);
			if (i >= 0 && j >= 0 && i < n && j < n) for (int a = 0; a < 4; a++) for (int b = 0; b < 4; b++) im.setRGB(i * 4 + a, j * 4 + b, 0xFFFFFF);
		}
		for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (gor[i][j]) {
			double x = Math.floor(cx) - R + i + 0.5, z = Math.floor(cz) - R + j + 0.5;
			for (double[] kp : kapilar) if (Math.hypot(x - kp[0], z - kp[1]) <= 5) kapiHucre++;
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File("sr-nexus-" + takim + ".png"));
		} catch (java.io.IOException ex) {
			throw new java.io.UncheckedIOException(ex);
		}
		StringBuilder sb = new StringBuilder(String.format(Locale.ROOT, "%s nexus (%.1f,%.1f) yaricap %.1f, %d inhibitor kapisi (%d hucre), kuleler:", takim, cx, cz,
				yari, kapilar.size(), kapiHucre));
		for (Kule k : kuleler) sb.append(String.format(Locale.ROOT, " (%.1f,%.1f) menzil %.1f nexusa %.1f", k.getX(), k.getZ(), k.menzil(), Math.hypot(k.getX() - cx, k.getZ() - cz)));
		sb.append(String.format(Locale.ROOT, " | yakin dovus halkasi: %d hucre, vurulur %d, ulasilan %d/%d%s | on yay vurulur %d/%d | 550 birim: %d hucre, vurulur %d, vurulmadan ulasilan %d",
				yakinTop, yakinVur, yakinUlas, yakinTop, ornek, onVur, onTop, uzakTop, uzakVur, uzakUlas));
		return sb.toString();
	}

	/**
	 * Gerçek hedef alma: oyuncu (mavi katılımcı, hayatta kalma) her kırmızı koridor kulesinin koridorunda üç noktaya
	 * ışınlanır: kulenin hizasında uzak kenar, eksende menzil sınırının 1,5 blok içi ve 1,5 blok dışı. Kule 6 tick içinde
	 * oyuncuya kilitlenmeli ya da kilitlenmemeli; beklenen, aynı noktada {@link Kule#menzilde} (ölçümün kuralı).
	 */
	private void gercekHedef(List<Olcum> olcumler) {
		List<double[]> noktalar = s.computeOnServer(sv -> {
			ServerLevel level = VadiBoyutu.seviye(sv);
			VadiNoktalari n = VadiNoktalari.get(sv);
			List<double[]> l = new ArrayList<>();
			int no = 0;
			for (VadiYapisi y : Yapilar.hepsi()) {
				no++;
				if (!(y instanceof Kule k) || !k.takim().equals("kirmizi") || y.tur() == VadiYapisi.Tur.NEXUS_KULE) continue;
				int taban = (int) Math.floor(k.getY());
				Eksen e = eksen(k, n.koridor(k.koridor));
				double kayma = (k.getX() - e.p.x) * e.n.x + (k.getZ() - e.p.z) * e.n.z;
				double kaide = y.tur().genislik / 2.0 + 1.5;
				double t = kenar(level, e, 0, 0, taban, kayma >= 0 ? -1 : 1, k, kaide) - (kayma >= 0 ? -0.5 : 0.5);
				double on = k.menzilSiniri(e.d.x, e.d.z);
				// eksen doğrultusunda kulenin önü: kule + D·(sınır ± 1,5) (kulenin kendi hizasındaki çizgi)
				// duvarı dibinden yürüyen: kesitin uzak kenarından dışa 0,05 adımla duvara kadar, oyuncu merkezi duvardan 0,31 içeride
				int yon = kayma >= 0 ? -1 : 1;
				double tk = kenar(level, e, 0, 0, taban, yon, k, kaide);
				while (Math.abs(tk) < YAN + 1 && !Double.isNaN(ayak(level, e.nokta(0, tk + yon * 0.02).x, e.nokta(0, tk + yon * 0.02).z, taban))) tk += yon * 0.02;
				double dip = tk - yon * 0.01;
				for (double[] st : new double[][] {{0, Double.NaN}, {on - 1.5, kayma}, {on + 1.5, kayma}, {0, Double.NEGATIVE_INFINITY}}) {
					Vec3 p = st[1] == Double.NEGATIVE_INFINITY ? e.nokta(0, dip)
							: Double.isNaN(st[1]) ? e.nokta(0, t) : new Vec3(k.getX() + e.d.x * st[0], 0, k.getZ() + e.d.z * st[0]);
					double gy = ayak(level, p.x, p.z, taban);
					if (Double.isNaN(gy)) continue;
					l.add(new double[] {no - 1, p.x, gy, p.z});
				}
				// ölçümün bulduğu geçit (varsa): orada kule hedef almamalı
				for (Olcum o : olcumler) {
					if (o.gecitNokta() != null && o.takim().equals(k.takim()) && o.koridor().equals(k.koridor) && o.tur().equals(y.tur().id)) {
						l.add(new double[] {no - 1, o.gecitNokta()[0], o.gecitNokta()[1], o.gecitNokta()[2]});
					}
				}
			}
			return l;
		});
		int dogru = 0, toplam = 0, vurulan = 0;
		for (double[] nk : noktalar) {
			int idx = (int) nk[0];
			s.runOnServer(sv -> {
				for (Minyon m : List.copyOf(Minyonlar.canli())) m.discard();
				ServerPlayer p = oyuncu(sv);
				p.teleportTo(nk[1], nk[2], nk[3]);
				p.setHealth(p.getMaxHealth());
			});
			c.waitTicks(8);
			String r = s.computeOnServer(sv -> {
				Kule k = (Kule) Yapilar.hepsi().get(idx);
				ServerPlayer p = oyuncu(sv);
				boolean beklenen = k.menzilde(p), gercek = k.hedef() == p;
				p.setHealth(p.getMaxHealth());
				return (beklenen == gercek ? "+" : "-") + (gercek ? "V" : "_") + String.format(Locale.ROOT, " %s %s %s (%.1f,%.1f) beklenen %s (sekil %s, duvar yok %s, uzaklik %.1f), kule hedefi %s",
						k.takim(), k.koridor, k.tur().id, p.getX(), p.getZ(), beklenen, k.sekilIcinde(p.getX(), p.getZ(), p.getBbWidth() / 2), k.duvarYok(p),
						Math.hypot(p.getX() - k.getX(), p.getZ() - k.getZ()), k.hedef() == null ? "yok" : k.hedef() == p ? "oyuncu" : k.hedef().getName().getString());
			});
			satir("gercek hedef: " + r);
			toplam++;
			if (r.startsWith("+")) dogru++;
			if (r.charAt(1) == 'V') vurulan++;
		}
		kontrol(String.format(Locale.ROOT, "gercek hedef alma olcumun kuraliyla ayni (%d/%d nokta, %d noktada vurdu)", dogru, toplam, vurulan),
				dogru, toplam >= 12 && dogru == toplam && vurulan > 0 && vurulan < toplam);
	}
}
