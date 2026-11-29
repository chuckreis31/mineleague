package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.mac.HaritaOnarim;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Insaci;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiMaskesi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiPaketi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiSiniri;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yedek;
import com.kuzencraft.sampiyonlar.mac.yerlesim.Yerlesim;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Vadi'yi gerçek dünyaya yerleştirme (Ar-Ge 13 aşama B; {@link Yerlesim}, {@link Insaci}, {@link Yedek}). Normal üretilmiş bir
 * dünyada (sabit tohum) Vadi oyuncunun doğduğu yere yerleşir: maskenin ({@link VadiMaskesi}) bütün sütunları paketle aynı
 * (budama dahil), maskenin üstünde ağaç/dağ yok, altında boşluk/su yok, kutunun içindeki boş KD/GB köşeleri (maskeden uzak
 * sütunlar) hiç değişmedi, kenar yamacı oyun alanının hizasından başlıyor ve iç şeritte sıvı yok, tick bütçesi aşılmadı; yerleşim
 * etkin kurulum, ikinci yerleştirme reddediliyor. Dünya kipinde onarım ({@link HaritaOnarim}): bozulan bloklar paketteki hâline
 * döner. Kaldırma: yedekteki her sütun dünyayla bire bir aynı (bütün parçalar sayılır), önceden alınmış dört tam parça da
 * aynı, kayıt ve yedek silinmiş, Vadi noktaları eskisine dönmüş.
 * <p>Sınır ({@link VadiSiniri}): maskenin dışındaki sınır halkasının her hücresi (yerel y 0…35) bariyer ya da doğal katı blok,
 * maskenin her dış komşusu (çapraz dahil) halkada; onarım silinen halka bariyerlerini geri koyar; kaldırınca halkada bariyer
 * kalmaz. Maç sürerken alanın dışına ışınlanan bot maskenin içine geri alınır.
 * <p>Varlıklar (Fable 2 F14/F16): alandaki adlı / adsız inek, evcil kurt, köylü, adlı düşman alanın dışında sağlam zemine
 * taşınır; yerdeki eşya ve adsız düşman silinir; çerçeve ve zırh askısı yedeğe alınıp kaldırınca yerine döner. Kurulu Vadi'ye
 * yüklenen adlı düşman dışarı taşınır, adsızı kaldırılır. Yarım inşa (F15): sunucu inşanın ortasında kapanır, açılışta
 * bildirilir, kaldırma bozuk yedek dosyasını atlayıp yarım inşayı bire bir geri alır.
 * <p>Ekran görüntüleri: yerlesim-halka (kuzey kenarı, elde bariyerle görünür), yerlesim-ust, yerlesim-yamac, yerlesim-kose, yerlesim-kose-kd, yerlesim-kose-gb, yerlesim-kaldirildi;
 * kuşbakışı taramalar (maskenin dış hattı kırmızı, ölçüm kutusu koyu kırmızı)
 * {@code build/run/clientGameTest/yerlesim-{once,kurulu,sonra}.png}. Ölçümler log'da {@code [YERLESIM]}.
 */
@Katman(Katman.ORTA)
public class YerlesimTest extends TestTabani {
	private static final String TOHUM = "mineleague-yerlesim";

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		TumTestler.haritaGerekli();
		c = context;
		net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave kayitli;
		BlockPos yarimMerkez;
		String yarimOyuncu;
		try (TestSingleplayerContext dunya = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(st -> st.setSeed(TOHUM)).create()) {
			dunyaHazirla(dunya);
			s.runCommand("gamerule random_tick_speed 0");
			s.runCommand("gamerule spawn_mobs false");
			s.runCommand("gamemode creative @a");
			String gercek = gercekAd(s);
			// Sabit merkez: dünyanın doğma noktası (tohum sabit → her koşuda aynı yer). Oyuncunun kendi doğduğu yer bu noktanın
			// çevresinde koşudan koşuya ~10 blok oynuyordu; yere bağlı iki kırılganlık (28 Kasım: eğimde boğulan örümcek, sınır
			// denemesinin temizliğinde silinen yosun) ancak bazı koşularda düşüyordu. Başka yer denemek / düşen bir koşunun yerini
			// yeniden kurmak için -Dsampiyonlar.yerlesimMerkez=x,z (özetteki "merkez" değeri)
			String sabitYer = System.getProperty("sampiyonlar.yerlesimMerkez");
			int[] sabit = sabitYer != null
					? new int[] {Integer.parseInt(sabitYer.split(",")[0].trim()), Integer.parseInt(sabitYer.split(",")[1].trim())}
					: s.computeOnServer(sv -> {
						BlockPos d = sv.overworld().getRespawnData().pos();
						return new int[] {d.getX(), d.getZ()};
					});
			int sy = s.computeOnServer(sv -> {
				sv.overworld().getChunk(sabit[0] >> 4, sabit[1] >> 4);
				return sv.overworld().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sabit[0], sabit[1]);
			});
			s.runCommand(String.format(Locale.ROOT, "tp %s %d %d %d", gercek, sabit[0], sy, sabit[1]));
			c.waitTicks(20);
			dunya.getConnection().waitForChunksRender();

			// --- Yer: oyuncunun durduğu yer (sabit merkez), zemin ayak hizası ---
			BlockPos merkez = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				var p = oyuncu(sv);
				int x = p.getBlockX(), z = p.getBlockZ();
				l.getChunk(x >> 4, z >> 4);
				return new BlockPos(x, l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
			});
			VadiYerlesimi yer = s.computeOnServer(sv -> Yerlesim.merkezden(sv.overworld(), merkez));
			BoundingBox alan = yer.alan();
			KOKEN[0] = yer.kx();
			KOKEN[1] = yer.kz();
			satir("merkez " + merkez.toShortString() + ", köken " + yer.kx() + " " + yer.ky() + " " + yer.kz() + ", alan " + alan);
			String oncekiBoyut = s.computeOnServer(sv -> String.valueOf(VadiNoktalari.get(sv).boyut));

			// Dört tam parça (merkez, alan kenarı, yamaç, yamacın dışı): kaldırınca bire bir aynı olmalı
			int ky = yer.ky();
			int[][] parcalar = {
				{merkez.getX() >> 4, merkez.getZ() >> 4},
				{alan.minX() >> 4, (alan.minZ() + 40) >> 4},
				{(alan.minX() - 8) >> 4, (alan.maxZ() - 40) >> 4},
				{(alan.maxX() + 24) >> 4, merkez.getZ() >> 4}};
			// Üretimin bekleyen sıvı tikleri / komşu süslemeleri otursun (sabit 40 tick yetmiyordu: 21 Kasım @orta'da yamaç
			// parçasında 13 kahverengi mantar dökümden sonra, kurulumdan önce kırıldı; yedek de onlarsız alındı)
			java.util.Set<Long> parcaKomsu = new java.util.HashSet<>();
			for (int[] p : parcalar) parcaKomsu.addAll(komsulariyla(p[0], p[1]));
			List<int[]> once = oturt("dort parca", parcaKomsu, sv -> {
				List<int[]> l = new ArrayList<>();
				for (int[] p : parcalar) l.add(parcaDokumu(sv.overworld(), p[0], p[1]));
				return l;
			});
			s.runOnServer(sv -> kusbakisi(sv.overworld(), yer, "yerlesim-once"));
			// Aşama izleme: dışarıdaki (dördüncü) parça her aşamadan sonra ilk dökümle karşılaştırılır; fark hangi aşamada doğdu
			java.util.function.Consumer<String> izle = asama -> satir("parca izleme [" + asama + "]: "
					+ s.computeOnServer(sv -> parcaIzle(sv.overworld(), parcalar[3], once.get(3))));
			// Boş köşeler (SR'de KD, GB): kutunun içinde ama maskeden ve yamaçtan uzak sütunlar; kurulumda hiç değişmemeli.
			// Maskesi çerçeveyi dolduran haritada (Iron Vale: kare) boş köşe yoktur; o zaman liste boş, denetim "köşe yok" der.
			List<int[]> koseler = s.computeOnServer(sv -> koseSutunlari(yer));
			int[] cerceveSayim = s.computeOnServer(sv -> cerceveSayimi());
			boolean koseBekle = cerceveSayim[1] > 400; // köşe karelerinde yamaçtan da uzak maske dışı sütun (≥ 400 ≈ 20×20)
			satir("cerceve: " + cerceveSayim[0] + " sutun, bos kose sutunu " + cerceveSayim[1] + ", kose ornegi " + koseler.size()
					+ (koseBekle ? "" : " (maske cerceveyi dolduruyor: bos kose yok)"));
			java.util.Set<Long> koseKomsu = new java.util.HashSet<>();
			for (int[] k : koseler) koseKomsu.addAll(komsulariyla((k[0] + KOKEN[0]) >> 4, (k[1] + KOKEN[1]) >> 4));
			List<int[]> koseOnce = oturt("kose sutunlari (" + koseler.size() + ")", koseKomsu, sv -> sutunDokumu(sv.overworld(), koseler));

			// --- Alandaki varlıklar (F14): canlılar dışarı taşınır, süs varlıkları yedeğe, geçiciler / adsız düşman silinir ---
			// Zorluk barışçıl olmasın (barışçılda düşmanlar kendiliğinden silinir); kaynak parçalar kurulum boyunca zorla yüklü:
			// test nesneleri parça boşalıp yeniden yüklenince bayatlamasın
			String zorluk = s.computeOnServer(sv -> sv.getWorldData().getDifficulty().getSerializedName());
			s.runCommand("difficulty easy");
			Varliklar varliklar = s.computeOnServer(sv -> varlikKur(sv, yer, merkez));
			zorla(varliklar, true);
			kontrol("test varliklari maskede kuruldu", varliklar.maskede(), varliklar.maskede());
			izle.accept("varliklar");

			// --- Doğrulama: burası uygun, Vadi boyutu değil ---
			String dogru = s.computeOnServer(sv -> String.valueOf(Yerlesim.dogrula(sv, sv.overworld(), yer, oyuncu(sv))));
			kontrol("dogrulama: yer uygun", dogru, "null".equals(dogru));
			String vadiBoyutu = s.computeOnServer(sv -> {
				ServerLevel v = VadiBoyutu.seviye(sv);
				return v == null ? "yok" : String.valueOf(Yerlesim.dogrula(sv, v, yer, null));
			});
			kontrol("dogrulama: Vadi boyutuna yerlestirilmez", vadiBoyutu, vadiBoyutu.contains("vadi_boyutu"));
			s.runCommand(String.format(Locale.ROOT, "execute as %s run vadi yerlestir %d %d %d", gercek, merkez.getX(), merkez.getY(), merkez.getZ())); // yalnız soru

			// --- Kurma ---
			long t0 = System.currentTimeMillis();
			s.runCommand(String.format(Locale.ROOT, "execute as %s run vadi yerlestir %d %d %d onay", gercek, merkez.getX(), merkez.getY(), merkez.getZ()));
			kontrol("insa basladi", "", s.computeOnServer(sv -> Insaci.calisiyor()));
			c.waitTicks(5);
			String oyuncuYeri = s.computeOnServer(sv -> {
				var p = oyuncu(sv);
				return p.getBlockX() + " " + p.getBlockZ();
			});
			boolean disarida = s.computeOnServer(sv -> {
				var p = oyuncu(sv);
				return p.getX() < alan.minX() - Insaci.YAMAC_EN_COK || p.getX() > alan.maxX() + Insaci.YAMAC_EN_COK
						|| p.getZ() < alan.minZ() - Insaci.YAMAC_EN_COK || p.getZ() > alan.maxZ() + Insaci.YAMAC_EN_COK;
			});
			kontrol("oyuncu alanin disina tasindi (" + oyuncuYeri + ")", "", disarida);
			int t = bekle(20 * 60 * 15, sv -> !Insaci.calisiyor());
			long sn = (System.currentTimeMillis() - t0) / 1000;
			Insaci.Olcum o = s.computeOnServer(sv -> Insaci.sonOlcum);
			kontrol("insa bitti (" + sn + " sn, " + t + " tick)", t, t >= 0 && o != null && o.tur() == Insaci.Tur.KUR);
			izle.accept("kurulum");
			if (o == null) {
				bitir("Yerlesim");
				return;
			}
			satir(String.format(Locale.ROOT, "OLCUM kur: %d parca, %d blok, sure %d ms, islem %d ms, en uzun tick %.1f ms, %d tick, yedek %.1f MB",
					o.parca(), o.blok(), o.sureMs(), o.islemMs(), o.enUzunTickMs(), o.tick(), o.yedekBayt() / 1e6));
			butce("kurmada", o);
			kontrol("yerlesim etkin kurulum", "", s.computeOnServer(sv -> yer.equals(Yerlesim.etkin(sv))));
			String ikinci = s.computeOnServer(sv -> String.valueOf(Yerlesim.dogrula(sv, sv.overworld(), yer, null)));
			kontrol("ikinci yerlestirme reddedilir", ikinci, ikinci.contains("zaten_var"));
			s.runCommand("vadi yerlesim durum");
			varlikDenetle(yer, varliklar);
			zorla(varliklar, false);
			dusmanKurali(yer, varliklar);
			izle.accept("F16");
			s.runCommand("difficulty " + zorluk);

			// --- Maskenin bütün sütunları paketle aynı mı (yol, yapı, su, hava: her blok; budama dahil) ---
			String paket = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				BoundingBox a = VadiYerlesimi.YEREL_ALAN;
				long esit = 0, n = 0, yol = 0, yolEsit = 0;
				int sutun = 0;
				StringBuilder fark = new StringBuilder();
				BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
				for (int lz = a.minZ(); lz <= a.maxZ(); lz++) {
					for (int lx = a.minX(); lx <= a.maxX(); lx++) {
						if (!VadiYerlesimi.maskede(lx, lz)) continue;
						sutun++;
						int budama = VadiPaketi.budamaZemini(lx, lz);
						for (int ly = 0; ly <= VadiPaketi.YEREL_UST; ly++) {
							BlockState olmali = VadiPaketi.yerlesimBlogu(lx, ly, lz, budama);
							BlockState var = l.getBlockState(q.set(lx + yer.kx(), ly + yer.ky(), lz + yer.kz()));
							n++;
							boolean yolYapi = yolYapi(olmali);
							if (yolYapi) yol++;
							if (olmali == var) {
								esit++;
								if (yolYapi) yolEsit++;
							} else if (fark.length() < 400) fark.append(String.format(Locale.ROOT, "(%d,%d,%d) %s!=%s ", lx, ly, lz, ad(var), ad(olmali)));
						}
					}
				}
				return (n - esit) + " fark / " + n + " blok, " + sutun + " sutun; yol/yapi " + yolEsit + "/" + yol + " " + fark;
			});
			satir("paket: " + paket);
			kontrol("maskenin butun bloklari paketle ayni (yol/yapi dahil)", paket, paket.startsWith("0 fark"));
			String kose = s.computeOnServer(sv -> {
				List<int[]> simdi = sutunDokumu(sv.overworld(), koseler);
				int fark = 0;
				StringBuilder ornek = new StringBuilder();
				for (int i = 0; i < simdi.size(); i++) {
					int[] a0 = koseOnce.get(i), a1 = simdi.get(i);
					for (int k = 0; k < a0.length; k++) {
						if (a0[k] == a1[k]) continue;
						fark++;
						if (ornek.length() < 300) ornek.append(String.format(Locale.ROOT, "(%d,%d,%d) %s->%s ", koseler.get(i)[0] + yer.kx(),
								k + sv.overworld().getMinY(), koseler.get(i)[1] + yer.kz(), ad(Block.stateById(a0[k])), ad(Block.stateById(a1[k]))));
					}
				}
				return fark + " fark, " + simdi.size() + " sutun " + ornek;
			});
			kontrol(koseBekle ? "bos koseler dogal arazi: hic degismedi" : "bos kose yok (maske cerceveyi dolduruyor): ornek sutun da yok", kose,
					kose.startsWith("0 fark") && (koseBekle ? koseler.size() > 100 : koseler.isEmpty()));

			// --- Üstte ağaç/dağ yok, altta boşluk/su yok ---
			String ustAlt = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				Random r = new Random(11);
				int ustTemiz = 0, altDolu = 0, n = 500;
				StringBuilder hata = new StringBuilder();
				int paketUst = yer.ky() + VadiPaketi.YEREL_UST;
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				for (int i = 0; i < n; i++) {
					int x = alan.minX() + r.nextInt(alan.getXSpan()), z = alan.minZ() + r.nextInt(alan.getZSpan());
					if (!yer.maskedeDunya(x, z)) {
						i--;
						continue;
					}
					if (l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1 <= paketUst) ustTemiz++;
					boolean dolu = true;
					StringBuilder sb = new StringBuilder();
					for (int y = yer.ky() - 3; y < yer.ky(); y++) {
						BlockState st = l.getBlockState(p.set(x, y, z));
						dolu &= !Insaci.bos(st);
						sb.append(ad(st)).append(' ');
					}
					if (dolu) altDolu++;
					else if (hata.length() < 400) hata.append("(").append(x).append(",").append(z).append(": ").append(sb).append(") ");
				}
				return ustTemiz + "/" + n + " ust temiz, " + altDolu + "/" + n + " alt dolu" + (hata.length() > 0 ? " | " + hata : "");
			});
			kontrol("alanin ustu bos, alti dolu (500 sutun)", ustAlt, ustAlt.startsWith("500/500 ust temiz, 500/500 alt dolu"));

			// --- Kenar yamacı: Vadi kenarından başlar, iç şeritte sıvı yok ---
			String yamac = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				Random r = new Random(13);
				int ic = 0, icKuru = 0, kenar = 0, kenarYakin = 0, enBuyukAdim = 0;
				StringBuilder hata = new StringBuilder();
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				BoundingBox ya = VadiYerlesimi.YEREL_ALAN;
				for (int i = 0; i < 4000 && ic < 400; i++) {
					int x = alan.minX() - Insaci.YAMAC_EN_COK + r.nextInt(alan.getXSpan() + 2 * Insaci.YAMAC_EN_COK);
					int z = alan.minZ() - Insaci.YAMAC_EN_COK + r.nextInt(alan.getZSpan() + 2 * Insaci.YAMAC_EN_COK);
					int lx = x - yer.kx(), lz = z - yer.kz();
					double d = Insaci.uzaklik(lx, lz), w = Insaci.genislik(yer, lx, lz);
					if (d == 0 || d > w || d / w >= 0.7) continue;
					ic++;
					BlockState ust = l.getBlockState(p.set(x, l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z));
					if (ust.getFluidState().isEmpty()) icKuru++;
					else if (hata.length() < 300) hata.append("sivi(").append(x).append(",").append(z).append(" d/w=").append(String.format(Locale.ROOT, "%.2f", d / w)).append(") ");
				}
				// Maskenin hemen dışındaki bütün sütunlar (d = 1): oyun alanının hizasında (kenar yüksekliği, ±2); en dik komşu farkı
				for (int lz = ya.minZ() - 1; lz <= ya.maxZ() + 1; lz++) {
					for (int lx = ya.minX() - 1; lx <= ya.maxX() + 1; lx++) {
						if (VadiYerlesimi.maskede(lx, lz) || Insaci.uzaklik(lx, lz) > 1.01) continue;
						int x = lx + yer.kx(), z = lz + yer.kz();
						l.getChunk(x >> 4, z >> 4);
						int h = zeminBul(l, x, z);
						int bek = yer.ky() + Insaci.kenarYuksekligi(lx, lz);
						kenar++;
						if (Math.abs(h - bek) <= 2) kenarYakin++;
						else if (hata.length() < 700) hata.append("kenar(").append(x).append(",").append(z).append(" h=").append(h).append(" bek=").append(bek)
								.append(" ").append(ad(l.getBlockState(p.set(x, h, z)))).append(") ");
						for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
							if (VadiYerlesimi.maskede(lx + d[0], lz + d[1])) continue;
							enBuyukAdim = Math.max(enBuyukAdim, Math.abs(zeminBul(l, x + d[0], z + d[1]) - h));
						}
					}
				}
				return icKuru + "/" + ic + " ic serit kuru, " + kenarYakin + "/" + kenar + " kenar Vadi zemininde (+-2), en buyuk adim " + enBuyukAdim
						+ (hata.length() > 0 ? " | " + hata : "");
			});
			satir("yamac: " + yamac);
			String[] yp = yamac.split("[ /,]+");
			kontrol("yamac ic seridi kuru, kenari Vadi zemininde", yamac, yp[0].equals(yp[1]) && Integer.parseInt(yp[5]) >= Integer.parseInt(yp[6]) * 0.95);
			s.runOnServer(sv -> kusbakisi(sv.overworld(), yer, "yerlesim-kurulu"));
			String halka = s.computeOnServer(sv -> halkaOlc(sv.overworld(), yer));
			satir("halka: " + halka);
			String[] hp = halka.split(" ");
			kontrol("sinir halkasi deliksiz: her hucre bariyer/dogal kati (dogal giris haric), maskenin her dis komsusu halkada", halka,
					Integer.parseInt(hp[0]) > 1000 && hp[2].equals("0") && hp[4].equals("0") && Integer.parseInt(hp[6]) > 0);
			kontrol("dogal giris sutunlarina bariyer konmadi", halka, hp[10].equals("0"));
			sinirDene(alan);
			izle.accept("sinir");
			kisaMac(dunya, alan, gercek);
			izle.accept("mac");

			// --- Ekran görüntüleri ---
			// Sınır halkası: kullanıcının açıklık bulduğu kuzey kenarı (maske yerel z −58, açıklık ≈ 74, −66), yaratıcıda elde bariyer: bariyerler görünür
			s.runCommand("gamemode creative " + gercek);
			s.runCommand("item replace entity " + gercek + " weapon.mainhand with minecraft:barrier");
			s.runCommand(String.format(Locale.ROOT, "tp %s %d %d %d 180 40", gercek, yer.kx() + 77, ky + 26, yer.kz() - 46));
			c.waitTicks(20);
			dunya.getConnection().waitForChunksRender();
			c.waitTicks(70); // bariyer işaret parçacıkları birikir
			c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
			c.takeScreenshot("yerlesim-halka");
			s.runCommand("item replace entity " + gercek + " weapon.mainhand with minecraft:air");
			s.runCommand("gamemode spectator " + gercek);
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d -45 35", gercek, alan.minX() + 20, ky + 70, alan.minZ() + 20), "yerlesim-ust");
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d -90 20", gercek, alan.minX() - 40, ky + 28, merkez.getZ() - 30), "yerlesim-yamac");
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d -45 25", gercek, alan.minX() - 30, ky + 45, alan.minZ() - 30), "yerlesim-kose");
			// Boş köşeler: KD (kutunun x+, z− köşesi) ve GB (x−, z+): doğal arazi kalır, Vadi'nin dış hattı köşeden uzakta
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d 45 30", gercek, alan.maxX() + 25, ky + 50, alan.minZ() - 25), "yerlesim-kose-kd");
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d -135 30", gercek, alan.minX() - 25, ky + 50, alan.maxZ() + 25), "yerlesim-kose-gb");
			// Harita yaması: geyik heykeli GB köşesindeki kayadan yanındaki taş platforma taşındı (maskenin içinde)
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d 136 15", gercek, yer.kx() + 4, ky + 22, yer.kz() + 204), "yerlesim-geyik");
			s.runCommand("gamemode creative " + gercek);

			// --- Dünya kipinde onarım: bozulan bloklar paketteki hâline döner ---
			String bozma = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				Random r = new Random(17);
				int n = 0;
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				for (int i = 0; i < 2000 && n < 40; i++) {
					int x = alan.minX() + r.nextInt(alan.getXSpan()), z = alan.minZ() + r.nextInt(alan.getZSpan());
					if (!yer.maskedeDunya(x, z)) continue; // maskenin dışı doğal arazi: onarılmaz
					int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
					if (y < ky) continue;
					l.setBlock(p.set(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
					l.setBlock(p.set(x, y + 5, z), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
					n++;
				}
				return String.valueOf(n);
			});
			// Sınır halkasından 24 bariyer silinir: onarım geri koymalı. Adım halkanın uzunluğundan (SR ~1500+ sütun, Iron Vale
			// karesi 1156): sabit 61 adım kısa halkada 24'e varmadan bitiyordu
			int silinen = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				int[] h = VadiMaskesi.halkaSutunlari();
				int n = 0, adim = Math.max(1, h.length / 2 / 30);
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				for (int i = 0; i < h.length && n < 24; i += 2 * adim) {
					if (VadiSiniri.girisSutunu(h[i], h[i + 1])) continue;
					int x = h[i] + yer.kx(), z = h[i + 1] + yer.kz();
					for (int y = ky + VadiSiniri.HALKA_UST; y >= ky; y--) {
						if (!l.getBlockState(p.set(x, y, z)).is(Blocks.BARRIER)) continue;
						l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
						n++;
						break;
					}
				}
				return n;
			});
			// Giriş istisnasından önce kurulmuş yerleşim: giriş sütunlarında bariyer vardı; onarım kaldırmalı
			int girisKonan = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				int[] h = VadiMaskesi.halkaSutunlari();
				int n = 0;
				for (int i = 0; i < h.length; i += 2) {
					if (!VadiSiniri.girisSutunu(h[i], h[i + 1])) continue;
					LevelChunk ch = l.getChunk((h[i] + yer.kx()) >> 4, (h[i + 1] + yer.kz()) >> 4);
					n += VadiSiniri.sutunDoldur(l, ch, h[i] + yer.kx(), h[i + 1] + yer.kz(), yer.ky());
				}
				VadiSiniri.girisTemizlenen = 0;
				return n;
			});
			s.runCommand("vadi onar");
			izle.accept("ekranlar");
			int to = bekle(20 * 120, sv -> !HaritaOnarim.suruyor());
			izle.accept("onarim");
			String onarim = s.computeOnServer(sv -> HaritaOnarim.sonSonuc);
			satir("onarim: " + onarim + " (" + to + " tick, bozulan " + bozma + " sutun)");
			String onarilan = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				Random r = new Random(17);
				int tutan = 0, n = 0;
				BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
				for (int i = 0; i < 2000 && n < 40; i++) {
					int x = alan.minX() + r.nextInt(alan.getXSpan()), z = alan.minZ() + r.nextInt(alan.getZSpan());
					// aynı rastgele dizi: bozulan sütunları yeniden bul (yüzey artık paketteki)
					if (!yer.maskedeDunya(x, z)) continue;
					int lx = x - yer.kx(), lz = z - yer.kz();
					int bz = VadiPaketi.budamaZemini(lx, lz);
					int y = -1;
					for (int yy = VadiPaketi.YEREL_UST; yy >= 0; yy--) if (!VadiPaketi.yerlesimBlogu(lx, yy, lz, bz).isAir()) { y = yy + ky; break; }
					if (y < ky) continue;
					n++;
					boolean ok = l.getBlockState(p.set(x, y, z)) == VadiPaketi.yerlesimBlogu(lx, y - ky, lz, bz)
							&& l.getBlockState(p.set(x, y + 5, z)).isAir() == (y + 5 - ky > VadiPaketi.YEREL_UST || VadiPaketi.yerlesimBlogu(lx, y + 5 - ky, lz, bz).isAir());
					if (ok) tutan++;
				}
				return tutan + "/" + n;
			});
			kontrol("onarim bozulan sutunlari paketteki haline dondurdu", onarilan + " (" + onarim + ")",
					to >= 0 && onarilan.split("/")[0].equals(onarilan.split("/")[1]) && !onarim.contains("blok=0 "));
			String halkaOnarim = s.computeOnServer(sv -> halkaOlc(sv.overworld(), yer));
			kontrol("onarim silinen " + silinen + " halka bariyerini geri koydu (" + onarim + ")", halkaOnarim,
					silinen == 24 && halkaSayisi(onarim) >= silinen && halkaOnarim.split(" ")[2].equals("0"));
			int girisTemizlenen = s.computeOnServer(sv -> VadiSiniri.girisTemizlenen);
			// Doğal giriş haritaya ait (harita.json → dogalGirisler; SR'de 15 halka sütunu, Iron Vale'de yok)
			int girisSutun = s.computeOnServer(sv -> {
				int[] h = VadiMaskesi.halkaSutunlari();
				int n = 0;
				for (int i = 0; i < h.length; i += 2) if (VadiSiniri.girisSutunu(h[i], h[i + 1])) n++;
				return n;
			});
			boolean girisTanimli = !com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().dogalGirisler().isEmpty();
			if (girisTanimli) {
				kontrol("onarim dogal giristeki eski bariyerleri kaldirdi (" + girisSutun + " sutun, " + girisKonan + " kondu, " + girisTemizlenen
						+ " kalkti)", halkaOnarim, girisSutun > 0 && girisKonan > 0 && girisTemizlenen == girisKonan && halkaOnarim.split(" ")[10].equals("0"));
			} else {
				kontrol("haritada dogal giris yok: halkada giris sutunu da kaldirilan bariyer de yok (" + girisSutun + " sutun, " + girisKonan
						+ " kondu, " + girisTemizlenen + " kalkti)", halkaOnarim, girisSutun == 0 && girisKonan == 0 && girisTemizlenen == 0);
			}

			// --- Kaldırma: yedeğin kopyası alınır, sonra her sütun yedekle karşılaştırılır ---
			Path kopya = s.computeOnServer(sv -> {
				Path kaynak = Yerlesim.klasor(sv).resolve(Yedek.KLASOR), hedef = Yerlesim.klasor(sv).resolveSibling("yerlesim_test_kopya");
				kopyala(kaynak, hedef);
				return hedef;
			});
			long t1 = System.currentTimeMillis();
			s.runCommand("vadi yerlesim kaldir onay");
			int tk = bekle(20 * 60 * 15, sv -> !Insaci.calisiyor());
			izle.accept("kaldirma");
			Insaci.Olcum ok = s.computeOnServer(sv -> Insaci.sonOlcum);
			kontrol("kaldirma bitti (" + (System.currentTimeMillis() - t1) / 1000 + " sn)", tk, tk >= 0 && ok != null && ok.tur() == Insaci.Tur.KALDIR);
			if (ok != null) satir(String.format(Locale.ROOT, "OLCUM kaldir: %d parca, %d blok, sure %d ms, islem %d ms, en uzun tick %.1f ms",
					ok.parca(), ok.blok(), ok.sureMs(), ok.islemMs(), ok.enUzunTickMs()));
			if (ok != null) butce("kaldirmada", ok);
			String yedekFark = s.computeOnServer(sv -> yedekKarsilastir(sv, kopya));
			kontrol("kaldirinca her sutun yedekle bire bir ayni", yedekFark, yedekFark.startsWith("0 fark"));
			geriKonanDenetle(varliklar);
			String halkaKalan = s.computeOnServer(sv -> halkaOlc(sv.overworld(), yer));
			kontrol("kaldirinca halkada bariyer kalmadi", halkaKalan, halkaKalan.split(" ")[6].equals("0") && halkaKalan.split(" ")[10].equals("0"));
			List<int[]> sonra = s.computeOnServer(sv -> {
				List<int[]> l = new ArrayList<>();
				for (int[] p : parcalar) l.add(parcaDokumu(sv.overworld(), p[0], p[1]));
				return l;
			});
			StringBuilder parcaFark = new StringBuilder();
			int toplamFark = 0, derinFark = 0;
			for (int i = 0; i < parcalar.length; i++) {
				int f = 0;
				for (int k = 0; k < once.get(i).length; k++) {
					if (once.get(i)[k] == sonra.get(i)[k]) continue;
					BlockState a0 = Block.stateById(once.get(i)[k]), a1 = Block.stateById(sonra.get(i)[k]);
					// sıvı akışı ya da aynı bloğun durumu (çitin bağlantısı, suya batma)
					boolean sivi = (a0.isAir() || !a0.getFluidState().isEmpty()) && (a1.isAir() || !a1.getFluidState().isEmpty())
							|| a0.getBlock() == a1.getBlock();
					int yy = k / 256 - 64;
					// inşacının hiç erişmediği derinlik (dolgu sınırının altı: mağarada lav+su → kırıktaş) ya da Vadi altında sıvı/blok durumu
					if (yy < ky - Insaci.DOLGU_SINIRI || sivi && yy < ky) { // Vadi'nin altında mağara suyunun doğal akışı (yedek karşılaştırması 0 fark: inşacı değil)
						derinFark++;
						continue;
					}
					if (f++ < 6) satir(String.format(Locale.ROOT, "parca fark (%d,%d,%d) %s -> %s", (parcalar[i][0] << 4) + (k & 15), k / 256 - 64,
							(parcalar[i][1] << 4) + ((k >> 4) & 15), ad(Block.stateById(once.get(i)[k])), ad(Block.stateById(sonra.get(i)[k]))));
				}
				toplamFark += f;
				parcaFark.append(f).append(' ');
			}
			kontrol("dort tam parca yerlesimden onceki haliyle ayni (fark: " + parcaFark + "; Vadi altinda dogal sivi akisi/blok durumu " + derinFark + ")",
					toplamFark, toplamFark == 0);
			String kayit = s.computeOnServer(sv -> Yerlesim.kayit(sv) + " yedek=" + Files.exists(Yerlesim.klasor(sv).resolve(Yedek.KLASOR))
					+ " boyut=" + VadiNoktalari.get(sv).boyut);
			kontrol("kayit ve yedek silindi, noktalar eskisi (" + oncekiBoyut + ")", kayit, kayit.equals("null yedek=false boyut=" + oncekiBoyut));
			s.runOnServer(sv -> kusbakisi(sv.overworld(), yer, "yerlesim-sonra"));
			s.runCommand("gamemode spectator " + gercek);
			ekran(dunya, String.format(Locale.ROOT, "tp %s %d %d %d -90 20", gercek, alan.minX() - 40, ky + 28, merkez.getZ() - 30), "yerlesim-kaldirildi");
			s.runCommand("gamemode creative " + gercek);
			kayitli = dunya.getWorldSave();
			yarimMerkez = merkez;
			yarimOyuncu = gercek;
		}
		yarimInsa(kayitli, yarimMerkez, yarimOyuncu);
		bitir("Yerlesim");
	}

	// --- Varlıklar (F14, F16) -------------------------------------------------------------------------------------------

	/** Test varlıkları (sunucu nesneleri; parça boşalınca kaldırılma nedeni UNLOADED_TO_CHUNK olur, konumu kalır). */
	private record Varliklar(boolean maskede, List<net.minecraft.world.entity.Entity> tasinacak, List<net.minecraft.world.entity.Entity> silinecek,
			List<net.minecraft.world.entity.Entity> yedeklenecek, BlockPos cerceve, BlockPos aski, BlockPos kaynak) {}

	/**
	 * Merkezin 48 blok doğusu, 40 blok güneyi (dört tam parçadan ve komşularından uzak; en yakın kenar doğu): adlı inek,
	 * adsız inek, evcil kurt, köylü, adlı sürüngen (taşınır); adsız örümcek, yerde elmas (silinir); taşa asılı elmaslı çerçeve,
	 * zırh askısı (yedeğe). Yaratıkların yapay zekası kapalı (yürümesinler).
	 */
	private static Varliklar varlikKur(MinecraftServer sv, VadiYerlesimi yer, BlockPos merkez) {
		ServerLevel l = sv.overworld();
		int x0 = merkez.getX() + 48, z0 = merkez.getZ() + 40;
		boolean maskede = true;
		for (int dz = 0; dz <= 8; dz++) for (int dx = 0; dx <= 8; dx++) maskede &= yer.maskedeDunya(x0 + dx, z0 + dz);
		l.getChunk(x0 >> 4, z0 >> 4);
		var p = oyuncu(sv);
		List<net.minecraft.world.entity.Entity> tasi = new ArrayList<>(), sil = new ArrayList<>(), yedek = new ArrayList<>();
		var ad = net.minecraft.world.entity.EntityTypes.COW.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		ad.setCustomName(net.minecraft.network.chat.Component.literal("Sarikiz"));
		tasi.add(koy(l, ad, x0, z0));
		tasi.add(koy(l, net.minecraft.world.entity.EntityTypes.COW.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND), x0 + 2, z0));
		var kurt = net.minecraft.world.entity.EntityTypes.WOLF.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		kurt.tame(p);
		kurt.setOrderedToSit(true);
		tasi.add(koy(l, kurt, x0 + 4, z0));
		tasi.add(koy(l, net.minecraft.world.entity.EntityTypes.VILLAGER.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND), x0 + 6, z0));
		// Adlı düşman: sürüngen (gündüz yanmaz, dar gövdeli; yapay zekâsı kapalı, patlamaz)
		var adliDusman = net.minecraft.world.entity.EntityTypes.CREEPER.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
		adliDusman.setCustomName(net.minecraft.network.chat.Component.literal("Dokumaci"));
		adliDusman.setPersistenceRequired(); // ad etiketi gibi (kodla verilen ad kalıcı yapmaz: oyuncu uzaklaşınca kaybolurdu)
		tasi.add(koy(l, adliDusman, x0, z0 + 3));
		sil.add(koy(l, net.minecraft.world.entity.EntityTypes.SPIDER.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND), x0 + 3, z0 + 3));
		var esya = new net.minecraft.world.entity.item.ItemEntity(l, x0 + 6.5, zemin(l, x0 + 6, z0 + 3), z0 + 3.5,
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
		esya.setUnlimitedLifetime();
		l.addFreshEntity(esya);
		sil.add(esya);
		// Taş blok ve güney yüzüne asılı çerçeve (blok da çerçeve de yedekten geri gelir)
		BlockPos tas = new BlockPos(x0 + 2, Math.max(zemin(l, x0 + 2, z0 + 6), zemin(l, x0 + 2, z0 + 7)), z0 + 6);
		l.setBlock(tas, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		l.setBlock(tas.south(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL); // çerçevenin yeri boş (asılı kalsın)
		var cerceve = new net.minecraft.world.entity.decoration.ItemFrame(l, tas.south(), net.minecraft.core.Direction.SOUTH);
		cerceve.setItem(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND));
		l.addFreshEntity(cerceve);
		yedek.add(cerceve);
		// Askı taş bir bloğun üstünde, iki blok boşlukta: yükseklik haritası sudan sayıldığında (göl, bataklık) askı suda dibe
		// batıyor, yedeğe battığı yerle yazılıp oraya geri konuyordu (21 Kasım @orta: y 63 → 60, test yerinde aradı)
		BlockPos askiYer = new BlockPos(x0 + 6, zemin(l, x0 + 6, z0 + 7), z0 + 7);
		l.setBlock(askiYer.below(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
		l.setBlock(askiYer, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		l.setBlock(askiYer.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
		var aski = new net.minecraft.world.entity.decoration.ArmorStand(l, askiYer.getX() + 0.5, askiYer.getY(), askiYer.getZ() + 0.5);
		l.addFreshEntity(aski);
		yedek.add(aski);
		return new Varliklar(maskede, tasi, sil, yedek, tas.south(), askiYer, new BlockPos(x0, 0, z0));
	}

	/** Test varlıklarının kaynak parçalarını zorla yükler / bırakır. */
	private void zorla(Varliklar v, boolean ac) {
		s.runOnServer(sv -> {
			int x0 = v.kaynak().getX(), z0 = v.kaynak().getZ();
			for (int cx = x0 >> 4; cx <= (x0 + 8) >> 4; cx++) for (int cz = z0 >> 4; cz <= (z0 + 8) >> 4; cz++) sv.overworld().setChunkForced(cx, cz, ac);
		});
		if (ac) bekle(100, sv -> sv.overworld().areEntitiesLoaded(ChunkPos.pack(v.kaynak().getX() >> 4, v.kaynak().getZ() >> 4)));
	}

	private static int zemin(ServerLevel l, int x, int z) {
		return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
	}

	/**
	 * Yaratığı sütunun ortasına koyar. Geniş gövdeli (örümcek, 1,4 blok) yaratığın boğulma kutusu komşu sütunlara taşar: eğimli
	 * arazide komşu blok gövdeye girer, yapay zekâsız yaratık kaçamaz ve ~8 sn'de boğulur (28 Kasım: Iron Vale'de kaynak parça
	 * 15. saniyede planlanıyor, örümcek kurulum onu silemeden ölüyordu; doğma noktasına göre bazı koşularda). Gövdenin taştığı
	 * sütunların en yükseğine konur (yapay zekâsı kapalı: düşmez).
	 */
	private static net.minecraft.world.entity.Entity koy(ServerLevel l, net.minecraft.world.entity.Mob m, int x, int z) {
		int r = Math.max(0, net.minecraft.util.Mth.ceil(m.getBbWidth() * 0.4 - 0.5)), y = zemin(l, x, z);
		for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) y = Math.max(y, zemin(l, x + dx, z + dz));
		m.snapTo(x + 0.5, y, z + 0.5, 0, 0);
		m.setNoAi(true);
		l.addFreshEntity(m);
		return m;
	}

	/** Varlığın durduğu yer güvenli mi: Vadi'nin dışında, ayağının altı sağlam ve sıvısız, ayağında sıvı yok. */
	private static String yerDurumu(ServerLevel l, VadiYerlesimi yer, net.minecraft.world.entity.Entity e) {
		BlockPos b = e.blockPosition();
		l.getChunk(b.getX() >> 4, b.getZ() >> 4);
		boolean disari = com.kuzencraft.sampiyonlar.mac.yerlesim.AlanVarliklari.disarida(yer, b.getX(), b.getZ());
		BlockState alt = l.getBlockState(b.below());
		boolean saglam = alt.getFluidState().isEmpty() && alt.isFaceSturdy(l, b.below(), net.minecraft.core.Direction.UP);
		boolean kuru = l.getFluidState(b).isEmpty();
		return (disari ? "disarida" : "ICERIDE") + (saglam ? "" : " ZEMIN-YOK(" + ad(alt) + ")") + (kuru ? "" : " SIVIDA");
	}

	/** Kurulumdan sonra: taşınanlar sağ ve dışarıda güvenli zeminde, silinenler ve yedeğe alınanlar dünyadan kalktı. */
	private void varlikDenetle(VadiYerlesimi yer, Varliklar v) {
		String tasinan = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			StringBuilder sb = new StringBuilder();
			int iyi = 0;
			for (var e : v.tasinacak()) {
				var neden = e.getRemovalReason();
				boolean sag = neden == null || neden == net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK; // parçası boşaldıysa konumu kalır
				String d = yerDurumu(l, yer, e);
				if (sag && d.equals("disarida")) iyi++;
				else sb.append(e.getType().toShortString()).append(sag ? "" : "(" + neden + ")").append(' ').append(d).append(' ')
						.append(e.blockPosition().toShortString()).append("; ");
			}
			return iyi + "/" + v.tasinacak().size() + " " + sb;
		});
		kontrol("F14: adli/evcil/koylu/hayvan/adli dusman alanin disinda saglam zeminde (" + tasinan + ")", tasinan,
				tasinan.startsWith(v.tasinacak().size() + "/"));
		String giden = s.computeOnServer(sv -> {
			int sil = 0, yedek = 0;
			StringBuilder kalan = new StringBuilder();
			for (var e : v.silinecek()) {
				if (e.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) sil++;
				else kalan.append(varlikDurumu(yer, e));
			}
			for (var e : v.yedeklenecek()) {
				if (e.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) yedek++;
				else kalan.append(varlikDurumu(yer, e));
			}
			int[] n = Insaci.sonVarliklar;
			return sil + "/" + v.silinecek().size() + " silindi, " + yedek + "/" + v.yedeklenecek().size() + " yedekte (sayac: tasinan " + n[0]
					+ ", yedek " + n[1] + ", silinen " + n[2] + ")" + (kalan.isEmpty() ? "" : " KALAN:" + kalan);
		});
		int[] n = s.computeOnServer(sv -> Insaci.sonVarliklar.clone());
		kontrol("F14: yerdeki esya ve adsiz dusman silindi, cerceve ve aski yedege alindi (" + giden + ")", giden,
				giden.startsWith(v.silinecek().size() + "/" + v.silinecek().size() + " silindi, " + v.yedeklenecek().size() + "/" + v.yedeklenecek().size())
						&& n[0] >= v.tasinacak().size() && n[1] >= v.yedeklenecek().size());
	}

	/** Beklenen işi görmemiş test varlığının durumu (tür, kaldırılma nedeni, konum, maskede mi): düşen denetimin mesajı için. */
	private static String varlikDurumu(VadiYerlesimi yer, net.minecraft.world.entity.Entity e) {
		BlockPos b = e.blockPosition();
		String hasar = "";
		if (e instanceof net.minecraft.world.entity.LivingEntity c) {
			var k = c.getLastDamageSource(Integer.MAX_VALUE);
			hasar = " son hasar " + (k == null ? "yok" : k.getMsgId()) + " can " + c.getHealth() + " yas " + c.tickCount;
		}
		return " " + e.getType().toShortString() + "(" + e.getRemovalReason() + ") " + b.toShortString() + " yerel " + (b.getX() - yer.kx()) + ","
				+ (b.getY() - yer.ky()) + "," + (b.getZ() - yer.kz()) + (yer.maskedeDunya(b.getX(), b.getZ()) ? " maskede" : " MASKE-DISI") + hasar + ";";
	}

	/**
	 * F16: kurulu Vadi'de (maç yok) alana yüklenen adlı düşman alanın dışına taşınır, adsız düşman kaldırılır.
	 */
	private void dusmanKurali(VadiYerlesimi yer, Varliklar v) {
		// Oyuncunun 64 blok yakınında bir maske sütunu (uzaktaki adsız düşman doğal yolla hemen kaybolur: kuralın kendisi
		// ölçülsün; oyuncu yerinden oynamaz, sınır denemesi oyuncuya en yakın kenarı kullanır)
		int[] yerX = s.computeOnServer(sv -> {
			var p = oyuncu(sv);
			int px = p.getBlockX(), pz = p.getBlockZ();
			int[] en = null;
			for (int dz = -64; dz <= 64; dz++) for (int dx = -64; dx <= 64; dx++) {
				int x = px + dx, z = pz + dz;
				if (dx * dx + dz * dz > 64 * 64 || !yer.maskedeDunya(x, z) || !yer.maskedeDunya(x + 4, z) || !yer.maskedeDunya(x - 2, z)) continue;
				if (en == null || dx * dx + dz * dz < en[2]) en = new int[] {x, z, dx * dx + dz * dz};
			}
			return en;
		});
		kontrol("F16: oyuncunun 64 blok yakininda maske sutunu bulundu", String.valueOf(yerX != null), yerX != null);
		if (yerX == null) return;
		List<net.minecraft.world.entity.Entity> l2 = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.kaldirilanMob = 0;
			com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.tasinanMob = 0;
			int x = yerX[0], z = yerX[1];
			l.getChunk(x >> 4, z >> 4);
			var adli = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			adli.setCustomName(net.minecraft.network.chat.Component.literal("Patron"));
			var adsiz = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(l, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			return List.of(koy(l, adli, x + 2, z), koy(l, adsiz, x, z));
		});
		int t = bekle(200, sv -> com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.tasinanMob > 0 || l2.get(0).isRemoved());
		String sonuc = s.computeOnServer(sv -> {
			var adli = l2.get(0);
			var adsiz = l2.get(1);
			return (adli.isRemoved() && adli.getRemovalReason().shouldDestroy() ? "adli-silindi" : "adli " + yerDurumu(sv.overworld(), yer, adli)) + ", adsiz "
					+ (adsiz.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED ? "kaldirildi" : "duruyor") + " (tasinan "
					+ com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.tasinanMob + ", kaldirilan "
					+ com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu.kaldirilanMob + ")";
		});
		kontrol("F16: Vadi'de adli dusman disari tasindi, adsiz dusman kaldirildi (" + sonuc + ", " + t + " tick)", sonuc,
				sonuc.startsWith("adli disarida") && sonuc.contains("adsiz kaldirildi (tasinan ") && !sonuc.contains("tasinan 0,") && !sonuc.contains("kaldirilan 0)"));
		s.runOnServer(sv -> l2.get(0).discard()); // dışarıdaki zombi
	}

	/** Kaldırmadan sonra: çerçeve (elmasıyla) ve zırh askısı eski yerlerinde. */
	private void geriKonanDenetle(Varliklar v) {
		String once = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			boolean yuklu = l.getChunkSource().getChunkNow(v.cerceve().getX() >> 4, v.cerceve().getZ() >> 4) != null;
			StringBuilder gk = new StringBuilder();
			for (var e : Insaci.sonGeriKonan) gk.append(e.getType().toShortString()).append(e.blockPosition().toShortString()).append(" silindi=").append(e.getRemovalReason())
					.append(" bulunur=").append(l.getEntity(e.getUUID()) != null).append("; ");
			return gk + "yuklu=" + yuklu + " varlik=" + l.areEntitiesLoaded(ChunkPos.pack(v.cerceve().getX() >> 4, v.cerceve().getZ() >> 4)) + " cerceve="
					+ l.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(v.cerceve()).inflate(2)).size();
		});
		satir("kaldirmadan hemen sonra: " + once);
		// Askı yedeğe alındığı yerde aranır (kurulumda silinen nesnenin son konumu): yedek varlığı olduğu yere geri koymalı
		BlockPos askiYedekte = s.computeOnServer(sv -> v.yedeklenecek().get(1).blockPosition());
		if (!askiYedekte.equals(v.aski())) satir("aski kurulumdan once yer degistirmis: " + v.aski().toShortString() + " -> " + askiYedekte.toShortString());
		zorla(v, true);
		// Parça kaldırmanın biletiyle yeni boşaldıysa varlıkları diskten yeniden yüklenir: görünene dek (en çok 10 sn)
		int tg = bekle(200, sv -> !sv.overworld().getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,
				new net.minecraft.world.phys.AABB(v.cerceve()).inflate(0.5)).isEmpty() && !sv.overworld().getEntitiesOfClass(
						net.minecraft.world.entity.decoration.ArmorStand.class, new net.minecraft.world.phys.AABB(askiYedekte).inflate(0.5)).isEmpty());
		satir("geri konanlar " + tg + " tickte gorundu");
		String sonuc = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			var cerceveler = l.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, new net.minecraft.world.phys.AABB(v.cerceve()).inflate(0.5));
			var askilar = l.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class, new net.minecraft.world.phys.AABB(askiYedekte).inflate(0.5));
			boolean elmas = !cerceveler.isEmpty() && cerceveler.get(0).getItem().is(net.minecraft.world.item.Items.DIAMOND);
			return "cerceve " + cerceveler.size() + (elmas ? " elmasli" : "") + ", aski " + askilar.size() + ", tas " + ad(l.getBlockState(v.cerceve().north()))
					+ ", geri konan " + Insaci.sonVarliklar[1] + " | yakindakiler: " + l.getEntities((net.minecraft.world.entity.Entity) null,
							new net.minecraft.world.phys.AABB(v.cerceve()).inflate(48), e -> e instanceof net.minecraft.world.entity.decoration.ItemFrame
									|| e instanceof net.minecraft.world.entity.decoration.ArmorStand).stream()
							.map(e -> e.getType().toShortString() + "@" + e.blockPosition().toShortString()).toList() + " beklenen " + v.cerceve().toShortString()
					+ " / " + askiYedekte.toShortString();
		});
		zorla(v, false);
		kontrol("F14: kaldirinca cerceve (elmasiyla) ve zirh askisi yerine dondu (" + sonuc + ")", sonuc,
				sonuc.startsWith("cerceve 1 elmasli, aski 1, tas stone"));
	}

	// --- Yarım inşa (F15) --------------------------------------------------------------------------------------------------

	/**
	 * Sunucu inşanın ortasında kapanır: yeniden açılışta yarım yerleşim bulunur (konsol + yetkili oyuncuya tıklanır satır),
	 * {@code durum} "insa"; yedek klasöründe okunamayan bir dosya ve kalmış bir {@code .tmp} varken kaldırma durmaz, bozuk
	 * dosyayı atlayıp ayrı klasörde saklar, yarım inşanın her sütunu yedekle bire bir döner, kayıt silinir.
	 */
	private void yarimInsa(net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave kayitli, BlockPos merkez, String gercek) {
		float kesilen;
		try (TestSingleplayerContext d = kayitli.open()) {
			d.getConnection().waitForChunksRender();
			s = d.getServer();
			s.runCommand("gamemode creative @a");
			s.runCommand(String.format(Locale.ROOT, "execute as %s run vadi yerlestir %d %d %d onay", gercek, merkez.getX(), merkez.getY(), merkez.getZ()));
			int t = bekle(20 * 60 * 5, sv -> Insaci.ilerleme() >= 0.12F);
			kesilen = s.computeOnServer(sv -> Insaci.ilerleme());
			kontrol("yarim insa: is ilerledi (%" + (int) (kesilen * 100) + ")", t, t >= 0 && kesilen < 1);
		} // dünya kapanır: inşa yarıda kalır
		try (TestSingleplayerContext d = kayitli.open()) {
			d.getConnection().waitForChunksRender();
			s = d.getServer();
			c.waitTicks(20);
			String acilis = s.computeOnServer(sv -> Yerlesim.yarimIs + " " + (Yerlesim.kayit(sv) == null ? "kayit-yok" : Yerlesim.kayit(sv).durum)
					+ " calisiyor=" + Insaci.calisiyor());
			kontrol("yarim insa: acilista bulundu (" + acilis + ")", acilis, acilis.equals("insa insa calisiyor=false"));
			boolean bildirim = c.computeOnClient(mc -> {
				try {
					var f = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
					f.setAccessible(true);
					for (Object m : (List<?>) f.get(mc.gui.hud.getChat())) {
						var icerik = ((net.minecraft.client.multiplayer.chat.GuiMessage) m).content();
						if (icerik.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
								&& tc.getKey().equals("sampiyonlar.yerlesim.yarim_insa")) return true;
					}
				} catch (ReflectiveOperationException e) {
					throw new RuntimeException(e);
				}
				return false;
			});
			// Tek oyunculu test dünyası oyuncuya op vermeyebilir: o zaman bildirimin kendisi (tıklanır satır) denetlenir
			boolean op = s.computeOnServer(sv -> Yerlesim.yetkili(oyuncu(sv)));
			boolean satirVar = s.computeOnServer(sv -> Yerlesim.yarimMesaji(sv, "tr_tr") != null);
			kontrol("yarim insa: yetkili oyuncuya giriste bildirildi (op=" + op + ", sohbette=" + bildirim + ")", bildirim, op ? bildirim : satirVar);
			// Yedeğin kopyası (karşılaştırma için), sonra bozuk bir dosya ve kalmış bir .tmp
			Path kopya = s.computeOnServer(sv -> {
				Path kaynak = Yerlesim.klasor(sv).resolve(Yedek.KLASOR), hedef = Yerlesim.klasor(sv).resolveSibling("yerlesim_test_yarim");
				kopyala(kaynak, hedef);
				try {
					int bx = (merkez.getX() >> 4) + 40, bz = merkez.getZ() >> 4;
					Files.write(Yedek.dosya(kaynak, bx, bz), new byte[] {1, 2, 3, 4, 5});
					Files.write(kaynak.resolve("c.0.0.nbt.tmp"), new byte[] {9, 9});
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
				return hedef;
			});
			s.runCommand("vadi yerlesim kaldir onay");
			int tk = bekle(20 * 60 * 10, sv -> !Insaci.calisiyor());
			String sonuc = s.computeOnServer(sv -> {
				Insaci.Olcum o = Insaci.sonOlcum;
				boolean saklandi = Files.exists(Yerlesim.klasor(sv).resolve(Insaci.OKUNAMAYAN).resolve(Yedek.dosya(Path.of("."), (merkez.getX() >> 4) + 40,
						merkez.getZ() >> 4).getFileName()));
				return (o != null ? o.tur() + " " + o.parca() + " parca" : "olcum-yok") + ", okunamayan " + Insaci.sonVarliklar[3] + (saklandi ? " saklandi" : " SAKLANMADI")
						+ ", kayit " + Yerlesim.kayit(sv) + ", yarim " + Yerlesim.yarimIs;
			});
			kontrol("yarim insa: kaldirma bozuk dosyayi atlayip bitti (" + sonuc + ")", sonuc,
					tk >= 0 && sonuc.startsWith("KALDIR ") && sonuc.contains("okunamayan 1 saklandi, kayit null, yarim null"));
			String fark = s.computeOnServer(sv -> yedekKarsilastir(sv, kopya));
			kontrol("yarim insa: kaldirinca her sutun yedekle bire bir ayni", fark, fark.startsWith("0 fark"));
		}
	}

	/**
	 * Güvenlik (Ar-Ge 13 incelemesi): oyuncunun yanındaki kenarda dışarıdan içeri su akmaz, piston dışarıdan içeri blok itemez;
	 * içeride akan su kirli işaretlenir ve maç başı (kirli) onarımı onu geri alır.
	 */
	private void sinirDene(BoundingBox alan) {
		// Oyuncuya en yakın kenar noktası E (içeride), dışa doğru yön (dx, dz); O = dışarıdaki komşu
		int[] k = s.computeOnServer(sv -> {
			var p = oyuncu(sv);
			int ex = Math.clamp(p.getBlockX(), alan.minX(), alan.maxX()), ez = Math.clamp(p.getBlockZ(), alan.minZ(), alan.maxZ());
			int dx = p.getBlockX() < alan.minX() ? -1 : p.getBlockX() > alan.maxX() ? 1 : 0, dz = dx != 0 ? 0 : p.getBlockZ() < alan.minZ() ? -1 : 1;
			// Kutunun kenarından içeri, maskenin ilk sütununa (sınır maskenin dış hattı)
			for (int i = 0; i < 200 && !AlanSiniriTesti.icinde(alan, new BlockPos(ex, 0, ez)); i++) {
				ex -= dx;
				ez -= dz;
			}
			return new int[] {ex, ez, dx, dz};
		});
		int ex = k[0], ez = k[1], dx = k[2], dz = k[3];
		String sonuc = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			BlockPos e = new BlockPos(ex, 0, ez), o = e.offset(dx, 0, dz);
			// O sınır halkasında: zemini bariyersiz ölçülür, deney blokları halkanın bariyerlerinin yerine konur (onarım geri koyar)
			int y = Math.max(zeminBul(l, o.getX(), o.getZ()) + 1, l.getHeight(Heightmap.Types.MOTION_BLOCKING, ex, ez)) + 1;
			sinirKutusu[0] = sinirKutusuDok(l, o, y);
			// Su: O'da, altı dolu kaynak; piston: O'nun 2 üstünde taş, pistonu bir dışarıda, içe bakar, kızıltaş bloğuyla
			l.setBlock(o.atY(y - 1), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
			l.setBlock(o.atY(y), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			BlockPos tas = o.atY(y + 3), piston = tas.offset(dx, 0, dz);
			l.setBlock(tas, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
			l.setBlock(piston, Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING,
					dx < 0 ? net.minecraft.core.Direction.EAST : dx > 0 ? net.minecraft.core.Direction.WEST : dz < 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH), Block.UPDATE_ALL);
			l.setBlock(piston.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
			// İçeride su: kenardan 15 blok içeride (akışı kenara varmasın)
			BlockPos ic = e.offset(-dx * 15, 0, -dz * 15);
			ic = ic.atY(l.getHeight(Heightmap.Types.MOTION_BLOCKING, ic.getX(), ic.getZ()));
			l.setBlock(ic, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
			return y + " " + ic.getY();
		});
		int y = Integer.parseInt(sonuc.split(" ")[0]), icY = Integer.parseInt(sonuc.split(" ")[1]);
		c.waitTicks(80);
		String sinir = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			BlockPos e = new BlockPos(ex, 0, ez), o = e.offset(dx, 0, dz);
			int iceriSu = 0;
			for (int i = 0; i < 4; i++) {
				for (int yy = y - 4; yy <= y + 1; yy++) {
					BlockPos q = e.offset(-dx * i, yy, -dz * i);
					boolean paketteSivi = !VadiPaketi.blok(q.getX() - alan.minX() + VadiYerlesimi.YEREL_ALAN.minX(), q.getY() - alan.minY(),
							q.getZ() - alan.minZ() + VadiYerlesimi.YEREL_ALAN.minZ()).getFluidState().isEmpty();
					if (!l.getFluidState(q).isEmpty() && !paketteSivi) iceriSu++;
				}
			}
			boolean disSu = !l.getFluidState(o.atY(y)).isEmpty();
			BlockPos tas = o.atY(y + 3);
			boolean tasYerinde = l.getBlockState(tas).is(Blocks.STONE) && l.getBlockState(e.atY(y + 3)).isAir();
			// İçerideki su: akan komşusu kirli mi
			BlockPos ic = e.offset(-dx * 15, icY, -dz * 15);
			int akan = 0, kirli = 0;
			for (int ax = -3; ax <= 3; ax++) for (int az = -3; az <= 3; az++) for (int ay = -3; ay <= 0; ay++) {
				BlockPos q = ic.offset(ax, ay, az);
				if (!l.getFluidState(q).isEmpty()) {
					akan++;
					if (HaritaOnarim.kirliMi(q)) kirli++;
				}
			}
			return iceriSu + " " + disSu + " " + tasYerinde + " " + akan + " " + kirli;
		});
		String[] p = sinir.split(" ");
		kontrol("sinir: disaridaki su iceri akmadi (" + sinir + ")", p[0], p[0].equals("0") && p[1].equals("true"));
		kontrol("sinir: piston disaridan iceri blok itemedi", p[2], p[2].equals("true"));
		kontrol("sinir: iceride akan su kirli isaretlendi (" + p[4] + "/" + p[3] + ")", p[3], Integer.parseInt(p[3]) > 1 && p[3].equals(p[4]));
		// Maç başı onarımı (yalnız kirli bölümler) içerideki suyu kaldırır
		s.runOnServer(sv -> {
			String h = HaritaOnarim.baslat(sv, null, false);
			if (h != null) throw new AssertionError("kirli onarim baslamadi: " + h);
		});
		bekle(20 * 60, sv -> !HaritaOnarim.suruyor());
		String kalan = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			BlockPos ic = new BlockPos(ex - dx * 15, icY, ez - dz * 15);
			int su = 0;
			for (int ax = -4; ax <= 4; ax++) for (int az = -4; az <= 4; az++) for (int ay = -4; ay <= 1; ay++) {
				BlockPos q = ic.offset(ax, ay, az);
				boolean paketteSivi = !VadiPaketi.blok(q.getX() - alan.minX() + VadiYerlesimi.YEREL_ALAN.minX(), q.getY() - alan.minY(),
						q.getZ() - alan.minZ() + VadiYerlesimi.YEREL_ALAN.minZ()).getFluidState().isEmpty();
				if (AlanSiniriTesti.icinde(alan, q) && !l.getFluidState(q).isEmpty() && !paketteSivi) su++;
			}
			return su + " " + HaritaOnarim.sonSonuc;
		});
		kontrol("kirli onarim iceride akan suyu geri aldi (" + kalan + ")", kalan, kalan.startsWith("0 "));
		// Dışarıdaki deney bloklarını kaldır: kutu deneyden önceki hâline döner (kaldırmada karşılaştırma bozulmasın). Eskiden
		// kutudaki bütün sıvılar havaya çevriliyordu ("hepsi yedeklenen yamaç sütunu" varsayımı): yamaç 8-12 blok, kutu 10 blok;
		// yamacın dışında kalan sütunlardaki doğal deniz suyu ve yosun (sıvılı blok) da siliniyor, su geri doluyor ama yosun
		// kısalmış kalıyordu (28 Kasım, merkez -328, 314: "dort tam parca" 6 fark)
		String geri = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			BlockPos o = new BlockPos(ex + dx, 0, ez + dz);
			int[] once = sinirKutusu[0];
			int sira = 0, n = 0;
			for (int ax = -SINIR_KUTU; ax <= SINIR_KUTU; ax++) for (int az = -SINIR_KUTU; az <= SINIR_KUTU; az++) for (int yy = y - 12; yy <= y + 5; yy++) {
				BlockPos q = o.offset(ax, yy, az);
				BlockState eski = Block.stateById(once[sira++]);
				if (AlanSiniriTesti.icinde(alan, q) || l.getBlockState(q) == eski) continue;
				l.setBlock(q, eski, Block.UPDATE_CLIENTS);
				n++;
			}
			return String.valueOf(n);
		});
		satir("sinir denemesi: disaridaki kutuda " + geri + " blok deneyden onceki haline dondu");
	}

	/** Sınır denemesinin dışarıdaki kutusu: O'nun çevresinde yatay bu kadar blok (akan su en çok 7 blok yayılır + pay). */
	private static final int SINIR_KUTU = 10;
	/** Kutunun deneyden önceki blokları ({@link #sinirKutusuDok}); deney bitince geri yazılır. */
	private final int[][] sinirKutusu = new int[1][];

	/** Kutunun blokları (O çevresinde ±{@link #SINIR_KUTU}, y − 12 … y + 5; geri yazmayla aynı sıra). */
	private static int[] sinirKutusuDok(ServerLevel l, BlockPos o, int y) {
		int en = 2 * SINIR_KUTU + 1;
		int[] d = new int[en * en * 18];
		int k = 0;
		for (int ax = -SINIR_KUTU; ax <= SINIR_KUTU; ax++) for (int az = -SINIR_KUTU; az <= SINIR_KUTU; az++) for (int yy = y - 12; yy <= y + 5; yy++) {
			d[k++] = Block.getId(l.getBlockState(o.offset(ax, yy, az)));
		}
		return d;
	}

	/**
	 * Yerleşim üstünde kısa botlu maç (A'nın çevirisiyle): oyuncu mavi, kırmızıya bot; yapılar ve nexuslar haritanın taşında,
	 * minyonlar koridorlarda ilerliyor, hepsi alanın içinde. Sonra maç iptal, botlar temizlenir.
	 */
	private void kisaMac(TestSingleplayerContext dunya, BoundingBox alan, String gercek) {
		// BotNexusTest gibi: iki bot (her takımda bir), oyuncu izleyici (maçta değil)
		s.runCommand("gamemode spectator " + gercek);
		s.runCommand("vadi bot ekle mavi kanli_balta orta");
		s.runCommand("vadi bot ekle kirmizi tas_dev orta");
		String hata = s.computeOnServer(com.kuzencraft.sampiyonlar.mac.Mac::baslat);
		kontrol("mac iki botla basladi", String.valueOf(hata), hata == null);
		int t = bekle(20 * 90, sv -> com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN);
		kontrol("mac oyun asamasina gecti", t, t >= 0);
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.mac.Mac.oyunSuresiAyarla(595));
		c.waitTicks(20 * 20);
		String mac = s.computeOnServer(sv -> {
			int ky = alan.minY();
			int yapi = 0, yapiDogru = 0, minyon = 0, minyonIcerde = 0, ilerleyen = 0;
			StringBuilder yanlis = new StringBuilder();
			for (var y : com.kuzencraft.sampiyonlar.mac.Yapilar.hepsi()) {
				yapi++;
				boolean ok = y.getY() > ky + 6 && y.getY() < ky + 40 && AlanSiniriTesti.icinde(alan, y.blockPosition());
				if (ok) yapiDogru++;
				else if (yanlis.length() < 300) yanlis.append(String.format(Locale.ROOT, "%s(%.0f,%.0f,%.0f) ", y.tur(), y.getX(), y.getY(), y.getZ()));
			}
			java.util.Map<String, Integer> enIleri = new java.util.HashMap<>();
			for (var m : com.kuzencraft.sampiyonlar.mac.Minyonlar.canli()) {
				minyon++;
				if (AlanSiniriTesti.icinde(alan, m.blockPosition()) && m.getY() > ky) minyonIcerde++;
				enIleri.merge(m.takim() + "/" + m.koridor, m.yolIndeks(), Math::max);
			}
			for (int v : enIleri.values()) if (v >= 3) ilerleyen++;
			int bot = 0, botIcerde = 0;
			for (var b : sv.getPlayerList().getPlayers()) {
				if (!(b instanceof com.kuzencraft.sampiyonlar.mac.Bot)) continue;
				bot++;
				if (AlanSiniriTesti.icinde(alan, b.blockPosition()) && b.level() == sv.overworld()) botIcerde++;
			}
			return yapiDogru + "/" + yapi + " yapi, " + minyonIcerde + "/" + minyon + " minyon icerde, " + ilerleyen + "/6 koridor ilerliyor, botlar icerde "
					+ botIcerde + "/" + bot + " " + yanlis;
		});
		satir("mac: " + mac);
		String[] p = mac.split("[ /,]+");
		kontrol("yerlesimde mac: yapilar zeminde, minyonlar icerde ve ilerliyor", mac,
				p[0].equals(p[1]) && Integer.parseInt(p[1]) >= 20 && p[3].equals(p[4]) && Integer.parseInt(p[4]) > 0 && Integer.parseInt(p[7]) >= 4
						&& mac.contains("botlar icerde 2/2"));
		// Mantıksal sınır: maç sürerken alanın dışına ışınlanan bot maskenin içine geri alınır
		String disari = s.computeOnServer(sv -> {
			var bot = sv.getPlayerList().getPlayers().stream().filter(b -> b instanceof com.kuzencraft.sampiyonlar.mac.Bot).findFirst().orElse(null);
			if (bot == null) return "yok";
			VadiYerlesimi yer = com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.sunucuYerlesimi(sv);
			// Kuzey kenarındaki halka sütunundan 6 blok dışarı (yerel z azalır)
			int[] h = VadiMaskesi.halkaSutunlari();
			int lx = 80, lz = Integer.MAX_VALUE;
			for (int i = 0; i < h.length; i += 2) if (h[i] == lx) lz = Math.min(lz, h[i + 1]);
			int x = lx + yer.kx(), z = lz - 6 + yer.kz();
			ServerLevel l = sv.overworld();
			l.getChunk(x >> 4, z >> 4);
			int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			VadiSiniri.geriAlmaSayisi = 0;
			bot.teleportTo(x + 0.5, y, z + 0.5);
			return bot.getUUID() + " " + x + "," + y + "," + z;
		});
		c.waitTicks(5);
		String geri = disari.equals("yok") ? "yok" : s.computeOnServer(sv -> {
			var bot = sv.getPlayerList().getPlayer(java.util.UUID.fromString(disari.split(" ")[0]));
			return bot == null ? "yok" : com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.yatayIcinde(bot.level(), bot.getX(), bot.getZ()) + " "
					+ VadiSiniri.geriAlmaSayisi + " " + bot.blockPosition().toShortString();
		});
		kontrol("macta disari isinlanan bot iceri geri alindi (" + disari + " -> " + geri + ")", geri, geri.startsWith("true ") && !geri.startsWith("true 0 "));
		// Ekran: mavi üsten orta koridora bakış (dünya koordinatı A'nın çevirisiyle)
		VadiNoktalari.Us m = s.computeOnServer(sv -> VadiNoktalari.get(sv).us(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI));
		ekran(dunya, String.format(Locale.ROOT, "tp %s %.1f %.1f %.1f %.0f 30", gercek, m.x, m.y + 18, m.z, m.yaw), "yerlesim-mac");
		s.runOnServer(com.kuzencraft.sampiyonlar.mac.Mac::iptal);
		c.waitTicks(40);
		s.runCommand("vadi bot temizle");
		c.waitTicks(10);
		s.runCommand("gamemode creative " + gercek);
	}

	/**
	 * Sınır halkası ölçümü: "S sutun A acik B halkasiz-komsu K bariyer D dogal G giris-bariyer" ({@code A} = halka aralığında
	 * bariyer de doğal katı blok da olmayan hücre, doğal giriş sütunları hariç; {@code B} = maskeye 8-komşu olup halkada olmayan
	 * dış sütun; {@code G} = doğal giriş sütunlarındaki bariyer, 0 olmalı: {@link VadiSiniri#girisSutunu}).
	 */
	private static String halkaOlc(ServerLevel l, VadiYerlesimi yer) {
		int[] h = VadiMaskesi.halkaSutunlari();
		int[] a = VadiSiniri.aralik(l, yer.ky());
		int acik = 0, bariyer = 0, dogal = 0;
		StringBuilder ornek = new StringBuilder();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int girisBariyer = 0;
		for (int i = 0; i < h.length; i += 2) {
			int x = h[i] + yer.kx(), z = h[i + 1] + yer.kz();
			l.getChunk(x >> 4, z >> 4);
			boolean giris = VadiSiniri.girisSutunu(h[i], h[i + 1]);
			for (int y = a[0]; y <= a[1]; y++) {
				BlockState st = l.getBlockState(p.set(x, y, z));
				if (giris) {
					if (st.is(Blocks.BARRIER)) girisBariyer++; // doğal giriş: bariyer olmamalı (doğal blok kalabilir)
					continue;
				}
				if (st.is(Blocks.BARRIER)) bariyer++;
				else if (VadiSiniri.kapali(st)) dogal++;
				else {
					acik++;
					if (ornek.length() < 300) ornek.append(String.format(Locale.ROOT, "(%d,%d,%d) %s ", x, y, z, ad(st)));
				}
			}
		}
		// Deliksizlik: maskenin her dış komşusu (çapraz dahil) halkada mı
		int halkasiz = 0;
		BoundingBox ya = VadiYerlesimi.YEREL_ALAN;
		for (int lz = ya.minZ() - 1; lz <= ya.maxZ() + 1; lz++) {
			for (int lx = ya.minX() - 1; lx <= ya.maxX() + 1; lx++) {
				if (VadiYerlesimi.maskede(lx, lz) || VadiMaskesi.halkada(lx, lz)) continue;
				boolean komsu = false;
				for (int dz = -1; dz <= 1 && !komsu; dz++) for (int dx = -1; dx <= 1 && !komsu; dx++) komsu = VadiYerlesimi.maskede(lx + dx, lz + dz);
				if (komsu) halkasiz++;
			}
		}
		return (h.length / 2) + " sutun " + acik + " acik " + halkasiz + " halkasiz-komsu " + bariyer + " bariyer " + dogal + " dogal "
				+ girisBariyer + " giris-bariyer " + ornek;
	}

	/** Alanın (kutu + maske) sütunlarında mı (test yardımcısı; köken = kutunun köşesi − yerel köşe). */
	private static final class AlanSiniriTesti {
		static boolean icinde(BoundingBox a, BlockPos q) {
			BoundingBox y = VadiYerlesimi.YEREL_ALAN;
			return q.getX() >= a.minX() && q.getX() <= a.maxX() && q.getZ() >= a.minZ() && q.getZ() <= a.maxZ()
					&& VadiYerlesimi.maskede(q.getX() - (a.minX() - y.minX()), q.getZ() - (a.minZ() - y.minZ()));
		}
	}

	/** Yol/yapı bloğu mu (maske kuralındaki oyun içeriği; araclar/vadi_maskesi.py icerik())? */
	private static boolean yolYapi(BlockState st) {
		String a = ad(st);
		return a.equals("dirt_path") || a.equals("gravel") || a.equals("coarse_dirt") || a.equals("barrier") || a.endsWith("_carpet")
				|| a.endsWith("_concrete") || a.endsWith("_concrete_powder") || a.endsWith("terracotta") || a.contains("brick") || a.contains("andesite")
				|| a.contains("smooth_stone") || a.endsWith("_wall");
	}

	/** Onarım sonucundaki halka sayısı ({@code halka=N}). */
	private static int halkaSayisi(String sonuc) {
		var m = java.util.regex.Pattern.compile(" halka=([0-9]+) ").matcher(sonuc);
		return m.find() ? Integer.parseInt(m.group(1)) : -1;
	}

	/** Arazinin zemini: en üstteki boş olmayan blok (ağaç, bitki, sıvı, sınır halkasının bariyeri sayılmaz; {@link Insaci#bos}). */
	private static int zeminBul(ServerLevel l, int x, int z) {
		l.getChunk(x >> 4, z >> 4);
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z); y > l.getMinY(); y--) {
			BlockState st = l.getBlockState(p.set(x, y, z));
			if (!Insaci.bos(st) && !st.is(Blocks.BARRIER)) return y; // sınır halkasının bariyeri zemin değil
		}
		return l.getMinY();
	}

	/**
	 * Tick bütçesi (F35). Ölçüm duvar saati: paralel testte (3 Minecraft) işletim sistemi sunucu iş parçacığını bir tick
	 * ortasında bekletince o tick uzun görünür (yalnız çöp toplama düşülüyor). Bu tek tük olur; bölünmemiş iş ise her parçada
	 * tekrarlar (yüzlerce tick). Kural: en uzun tick ≤ {@link Insaci#UZUN_KAT} × bütçe; aşılırsa aşan tick'ler işin %1'ini
	 * (en az 2) geçmemeli ve hiçbiri 6 × bütçeyi aşmamalı (tek seferlik büyük iş, ör. bitiş tick'i, yine yakalanır).
	 */
	private void butce(String ne, Insaci.Olcum o) {
		double sinir = Insaci.UZUN_KAT * Insaci.BUTCE_MS;
		int izin = Math.max(2, o.tick() / 100);
		boolean tamam = o.enUzunTickMs() <= sinir || (o.uzunTick() <= izin && o.enUzunTickMs() <= 6 * Insaci.BUTCE_MS);
		kontrol(ne + " tick butcesi asilmadi (en uzun " + String.format(Locale.ROOT, "%.1f", o.enUzunTickMs()) + " ms; " + sinir
				+ " ms'yi asan " + o.uzunTick() + "/" + o.tick() + " tick, izin " + izin + ", hicbiri " + 6 * Insaci.BUTCE_MS + " ms ustu degil)",
				o.uzunTick(), tamam);
	}

	/** Parça ve sekiz komşusu (paket konumu). */
	private static List<Long> komsulariyla(int cx, int cz) {
		List<Long> l = new ArrayList<>();
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) l.add(ChunkPos.pack(cx + dx, cz + dz));
		return l;
	}

	/**
	 * Kurulum öncesi döküm, doğal arazi oturduktan sonra (F35). Parçalar dökümle ilk kez üretilir; bekleyen sıvı/düşen
	 * blok güncellemeleri ve komşu süslemelerinin kırdığı bloklar (mantar) parça ve komşuları tick almaya başlayınca işler.
	 * Eskiden döküm sabit bekleyişle alınıyordu: bu değişiklikler kurulum sırasında (inşacının biletiyle) işleyince
	 * "kurulum araziyi değiştirdi" görünüyordu; ne zaman işledikleri de paralel yükte parça üretiminin sırasına bağlı.
	 * Şimdi parçalar komşularıyla zorla yüklenip tick alır; döküm iki ardışık okumada (20 tick arayla) aynı olunca
	 * alınır (en çok 20 tur), zorlama kalkar. Kurulumun kendisi yine ölçülür: oturmuş araziyle karşılaştırılır.
	 */
	private List<int[]> oturt(String ad, java.util.Set<Long> parca, java.util.function.Function<MinecraftServer, List<int[]>> dokum) {
		s.runOnServer(sv -> {
			for (long p : parca) sv.overworld().setChunkForced(ChunkPos.getX(p), ChunkPos.getZ(p), true);
		});
		List<int[]> once = s.computeOnServer(dokum::apply);
		int tur = 0, degisen = 0;
		for (; tur < 20; tur++) {
			c.waitTicks(20);
			List<int[]> simdi = s.computeOnServer(dokum::apply);
			int fark = 0;
			for (int i = 0; i < simdi.size(); i++) {
				int[] a = once.get(i), b = simdi.get(i);
				for (int k = 0; k < a.length; k++) if (a[k] != b[k]) fark++;
			}
			once = simdi;
			if (fark == 0) break;
			degisen += fark;
		}
		s.runOnServer(sv -> {
			for (long p : parca) sv.overworld().setChunkForced(ChunkPos.getX(p), ChunkPos.getZ(p), false);
		});
		satir(ad + ": " + parca.size() + " parca zorla yuklendi, oturma " + (tur + 1) + " tur, oturana dek degisen blok " + degisen);
		return once;
	}

	/**
	 * Boş köşe sütunu mu: çerçevenin (yerleşim kutusu) dört köşe karesinden birinde (kenar = kısa kenarın dörtte biri), maskenin
	 * dışında ve en geniş yamaçtan uzak. Ölçü haritanın çerçevesinden gelir: SR'de dolu çıkan köşeler KD ve GB (eski sabit ölçü
	 * lx > 150, lz < 0 / lx < 20, lz > 150), Iron Vale'de hiçbiri. Yalnız köşeler: kenar ortasındaki ceplerde derin mağara lavı
	 * kurulumdan bağımsız akıp denetimi kirletiyor (28 Kasım, lol: y −44'te "air->lava").
	 */
	private static boolean bosKose(int lx, int lz) {
		BoundingBox a = VadiYerlesimi.YEREL_ALAN;
		int k = Math.min(a.getXSpan(), a.getZSpan()) / 4;
		boolean xKose = lx < a.minX() + k || lx > a.maxX() - k, zKose = lz < a.minZ() + k || lz > a.maxZ() - k;
		return xKose && zKose && !VadiYerlesimi.maskede(lx, lz) && Insaci.uzaklik(lx, lz) > Insaci.YAMAC_EN_COK + 1;
	}

	/** Boş köşe sütunları ({@link #bosKose}; yerel {x, z}, 2 blokta bir). */
	private static List<int[]> koseSutunlari(VadiYerlesimi yer) {
		List<int[]> l = new ArrayList<>();
		BoundingBox a = VadiYerlesimi.YEREL_ALAN;
		for (int lz = a.minZ(); lz <= a.maxZ(); lz += 2) {
			for (int lx = a.minX(); lx <= a.maxX(); lx += 2) if (bosKose(lx, lz)) l.add(new int[] {lx, lz});
		}
		return l;
	}

	/** Çerçevenin {sütun sayısı, boş köşe sütunu sayısı} (her sütun; {@link #bosKose}). */
	private static int[] cerceveSayimi() {
		BoundingBox a = VadiYerlesimi.YEREL_ALAN;
		int n = 0, kose = 0;
		for (int lz = a.minZ(); lz <= a.maxZ(); lz++) {
			for (int lx = a.minX(); lx <= a.maxX(); lx++) {
				n++;
				if (bosKose(lx, lz)) kose++;
			}
		}
		return new int[] {n, kose};
	}

	/** Sütunların bütün blokları (yerel sütun listesi; dünyanın dibinden tavanına). */
	private static List<int[]> sutunDokumu(ServerLevel l, List<int[]> sutunlar) {
		List<int[]> d = new ArrayList<>();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int[] c : sutunlar) {
			int x = c[0] + KOKEN[0], z = c[1] + KOKEN[1];
			l.getChunk(x >> 4, z >> 4);
			int[] s = new int[l.getHeight()];
			for (int y = l.getMinY(); y < l.getMinY() + l.getHeight(); y++) s[y - l.getMinY()] = Block.getId(l.getBlockState(p.set(x, y, z)));
			d.add(s);
		}
		return d;
	}

	/** Köşe sütunlarının dünya kökeni (kx, kz): kurulumdan önce yerleşim kaydı yok. */
	private static final int[] KOKEN = new int[2];

	private void ekran(TestSingleplayerContext dunya, String tp, String ad) {
		s.runCommand(tp);
		c.waitTicks(20);
		dunya.getConnection().waitForChunksRender();
		c.waitTicks(20);
		c.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		c.takeScreenshot(ad);
	}

	private static String ad(BlockState s) {
		return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
	}

	/** Parçanın bütün blokları (blok durumu kimliği). */
	private static int[] parcaDokumu(ServerLevel l, int cx, int cz) {
		LevelChunk ch = l.getChunk(cx, cz);
		int h = l.getHeight();
		int[] d = new int[16 * 16 * h];
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int k = 0;
		for (int y = l.getMinY(); y <= l.getMaxY(); y++)
			for (int z = 0; z < 16; z++)
				for (int x = 0; x < 16; x++) d[k++] = Block.getId(ch.getBlockState(p.set((cx << 4) + x, y, (cz << 4) + z)));
		return d;
	}

	/** Parçanın ilk dökümden farkı: "N fark" + ilk dört örnek (aşama izleme). */
	private static String parcaIzle(ServerLevel l, int[] parca, int[] once) {
		int[] simdi = parcaDokumu(l, parca[0], parca[1]);
		int n = 0;
		StringBuilder ornek = new StringBuilder();
		for (int k = 0; k < once.length; k++) {
			if (once[k] == simdi[k]) continue;
			if (n++ < 4) ornek.append(String.format(Locale.ROOT, " (%d,%d,%d) %s->%s", (parca[0] << 4) + (k & 15), k / 256 + l.getMinY(),
					(parca[1] << 4) + ((k >> 4) & 15), ad(Block.stateById(once[k])), ad(Block.stateById(simdi[k]))));
		}
		return n + " fark" + ornek;
	}

	private static void kopyala(Path kaynak, Path hedef) {
		try {
			Files.createDirectories(hedef);
			try (Stream<Path> s = Files.list(kaynak)) {
				for (Path f : s.toList()) Files.copy(f, hedef.resolve(f.getFileName()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	/** Yedeğin her sütununu dünyayla karşılaştırır: "N fark, M blok, K parça". */
	private static String yedekKarsilastir(MinecraftServer sv, Path klasor) {
		ServerLevel l = sv.overworld();
		long blok = 0, fark = 0;
		int parca = 0, varlik = 0, varlikVar = 0;
		StringBuilder ornek = new StringBuilder();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		try {
			for (Path f : Yedek.dosyalar(klasor)) {
				Yedek.Parca y = Yedek.oku(l, f);
				l.getChunk(y.cx(), y.cz());
				parca++;
				int k = 0;
				for (int i = 0; i < 256; i++) {
					if (y.alt()[i] > y.ust()[i]) continue;
					int x = (y.cx() << 4) + (i & 15), z = (y.cz() << 4) + (i >> 4);
					for (int yy = y.alt()[i]; yy <= y.ust()[i]; yy++) {
						BlockState olmali = y.palet()[y.bloklar()[k++]];
						blok++;
						if (l.getBlockState(p.set(x, yy, z)) != olmali) {
							fark++;
							if (ornek.length() < 300) ornek.append(String.format(Locale.ROOT, "(%d,%d,%d) %s!=%s ", x, yy, z, ad(l.getBlockState(p)), ad(olmali)));
						}
					}
				}
				for (var v : y.varliklar()) {
					varlik++;
					if (l.getBlockEntity(new BlockPos(v.getIntOr("x", 0), v.getIntOr("y", 0), v.getIntOr("z", 0))) != null) varlikVar++;
				}
			}
		} catch (IOException e) {
			return "okunamadi " + e;
		}
		return fark + " fark, " + blok + " blok, " + parca + " parca, blok varligi " + varlikVar + "/" + varlik + " " + ornek;
	}

	/** Kuşbakışı tarama (alan + yamaç + 24 blok): yüksekliğe göre gölgeli harita rengi, alan kutusu kırmızı çerçeve. */
	private static void kusbakisi(ServerLevel l, VadiYerlesimi yer, String ad) {
		BoundingBox a = yer.alan();
		int pay = Insaci.YAMAC_EN_COK + 24;
		int x0 = a.minX() - pay, z0 = a.minZ() - pay, w = a.getXSpan() + 2 * pay, h = a.getZSpan() + 2 * pay;
		java.awt.image.BufferedImage im = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
		int[][] yuk = new int[w][h];
		BlockPos.MutableBlockPos bp = new BlockPos.MutableBlockPos();
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < h; j++) {
				int x = x0 + i, z = z0 + j;
				l.getChunk(x >> 4, z >> 4);
				yuk[i][j] = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
			}
		}
		int zemin = yer.ky() + VadiYerlesimi.YEREL_ZEMIN;
		for (int i = 0; i < w; i++) {
			for (int j = 0; j < h; j++) {
				int x = x0 + i, z = z0 + j, y = yuk[i][j];
				BlockState st = l.getBlockState(bp.set(x, y, z));
				int renk = st.isAir() ? 0 : st.getMapColor(l, bp).col;
				int komsu = j > 0 ? yuk[i][j - 1] : y;
				float k = Math.max(0.5F, Math.min(1.4F, 1.0F + (y - zemin) * 0.008F + (y - komsu) * 0.08F)); // yükseklik + kuzey gölgesi
				int r = Math.min(255, (int) (((renk >> 16) & 255) * k)), g = Math.min(255, (int) (((renk >> 8) & 255) * k)), b = Math.min(255, (int) ((renk & 255) * k));
				boolean cerceve = (x == a.minX() || x == a.maxX()) && z >= a.minZ() && z <= a.maxZ()
						|| (z == a.minZ() || z == a.maxZ()) && x >= a.minX() && x <= a.maxX();
				boolean m = yer.maskedeDunya(x, z);
				boolean hat = m && (!yer.maskedeDunya(x + 1, z) || !yer.maskedeDunya(x - 1, z) || !yer.maskedeDunya(x, z + 1) || !yer.maskedeDunya(x, z - 1));
				boolean halka = st.is(Blocks.BARRIER) && VadiMaskesi.halkada(x - yer.kx(), z - yer.kz());
				im.setRGB(i, j, halka ? 0x30D0FF : hat ? 0xFF2020 : cerceve && (x + z) % 4 < 2 ? 0x801818 : (r << 16) | (g << 8) | b);
			}
		}
		try {
			javax.imageio.ImageIO.write(im, "png", new java.io.File(ad + ".png"));
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
