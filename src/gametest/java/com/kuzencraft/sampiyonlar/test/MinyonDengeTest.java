package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiHaritasi;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 5 (minyon dengesi): hazır Vadi haritasında kimsenin karışmadığı maçı 60+ oyun dakikası oynatır ve kaydeder:
 * hangi yapı hangi dakikada düştü, her koridorda iki dalga cephesinin konumu (koridor yolu boyunca blok), minyon sayıları,
 * takılan (hedefsiz ve yerinde sayan) minyonlar, minyon sınırına (180) dayanma.
 * <p>
 * Senaryolar (ortam değişkeni MDENGE = virgüllü liste; yoksa "bos,mavi18"):
 * <ul>
 *   <li>bos: maç başlar, tek oyuncu takımdan çıkarılır (katılımcı yok, iki takım da ortalama seviye 1),</li>
 *   <li>mavi18: kullanıcının durumu: tek oyuncu mavi takımda, seviye 18, yaratıcı modda haritadan uzakta (minyonlara karışmaz).</li>
 * </ul>
 * Hızlandırma: sunucu tick'i test görevi içinden art arda çağrılır (oyuncu haritadan uzakta, istemci pek bir şey çizmez).
 * Çıktı: konsol "[MDENGE]" + build/run/clientGameTest/minyon_denge_&lt;senaryo&gt;.txt.
 * <p>
 * Ek harita (Ar-Ge 26): MDENGE_HARITA = kimlik (ör. aram) kurulumdan önce {@code /vadi harita <kimlik>} seçer.
 */
@Katman(Katman.ELLE)
public class MinyonDengeTest extends TestTabani {
	private static final int DAKIKA = 1200;
	private static final int HEDEF_DK = System.getenv("MDENGE_DK") == null ? 62 : Integer.parseInt(System.getenv("MDENGE_DK"));
	/**
	 * Senaryoyu zorlama (Ar-Ge 21, rampadaki kule kalıntısı): MDENGE_YIK = "dk:anahtar,anahtar..." (anahtar = "mavi/orta/INHIB_KULE"
	 * gibi, günlükteki yapı adı); o dakikada bu yapılar öldürülür, minyonlar kalıntının yanından maç boyu geçer.
	 */
	private static final String YIK_ENV = System.getenv("MDENGE_YIK");
	private static final int YIK_DK = YIK_ENV == null || !YIK_ENV.contains(":") ? -1 : Integer.parseInt(YIK_ENV.substring(0, YIK_ENV.indexOf(':')).trim());
	private static final Set<String> YIK = YIK_DK < 0 ? Set.of() : Set.of(YIK_ENV.substring(YIK_ENV.indexOf(':') + 1).trim().split("\\s*,\\s*"));
	private final List<String> satirlar = new ArrayList<>();
	/** Ek harita (Ar-Ge 26): MDENGE_HARITA = kimlik; yoksa varsayılan harita (SR). */
	private static final String HARITA = System.getenv("MDENGE_HARITA");

	private void yaz(String s) {
		System.out.println("[MDENGE] " + s);
		satirlar.add(s);
	}

	@Override
	public void runTest(ClientGameTestContext c) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		if (HARITA == null) TumTestler.haritaGerekli(); // ek haritanın paketi jar'da (commit'li)
		String env = System.getenv("MDENGE");
		String[] senaryolar = (env == null || env.isBlank() ? "bos,mavi18" : env).split(",");
		for (int i = 0; i < senaryolar.length; i++) senaryo(c, senaryolar[i].trim(), i + 1);
	}

	private static String dk(int tick) {
		return String.format(Locale.ROOT, "%d:%02d", tick / DAKIKA, tick % DAKIKA / 20);
	}

	private void senaryo(ClientGameTestContext c, String ad, int no) {
		satirlar.clear();
		yaz("=== senaryo " + ad + " #" + no + " ===");
		try (TestSingleplayerContext dunya = c.worldBuilder().create()) {
			dunya.getConnection().waitForChunksRender();
			TestServerContext sv = dunya.getServer();
			sv.runCommand("gamerule advance_time false");
			if (HARITA != null) {
				sv.runCommand("vadi harita " + HARITA);
				yaz("harita " + com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().kimlik());
			}
			sv.runCommand("vadi kur onay");
			int bekle = 0;
			while (sv.computeOnServer(s -> VadiHaritasi.kuruluyor()) && bekle < 20 * 180) {
				c.waitTicks(10);
				bekle += 10;
			}
			yaz("harita kuruldu (" + bekle + " tick)");
			sv.runOnServer(s -> {
				int yasak = Ayarlar.get().macYasakSuresi;
				Ayarlar.get().macYasakSuresi = 0;
				ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				Takimlar.katil(p, Takimlar.MAVI);
				yaz("mac baslat: " + Mac.baslat(s));
				Ayarlar.get().macYasakSuresi = yasak; // sonraki testler (MacTest yasak aşaması) etkilenmesin
				ModNetworking.sec(p, ChampionRegistry.all().iterator().next().id());
			});
			c.waitTicks(5);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			bekle = 0;
			while (sv.computeOnServer(s -> Mac.asama()) != Mac.Asama.OYUN && bekle < 20 * 90) {
				c.waitTicks(10);
				bekle += 10;
			}
			c.runOnClient(mc -> mc.gui.setScreen(null));
			yaz("asama " + sv.computeOnServer(s -> Mac.asama()) + " (" + bekle + " tick)");
			boolean mavi18 = ad.equals("mavi18");
			sv.runOnServer(s -> {
				ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
				if (!mavi18) Takimlar.katil(p, null);
				// Haritadan uzakta: minyonları izlemesin (istemci yükü), ama Vadi boyutunda kalsın
				p.teleportTo(VadiBoyutu.seviye(s), 900.5, 120, 900.5, java.util.Set.of(), 0, 0, true);
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
				Mac.oyunSuresiAyarla(0);
			});
			c.waitTicks(20);
			Kayit k = sv.computeOnServer(Kayit::new);
			Method tickServer;
			try {
				tickServer = MinecraftServer.class.getDeclaredMethod("tickServer", BooleanSupplier.class);
				tickServer.setAccessible(true);
			} catch (ReflectiveOperationException e) {
				throw new RuntimeException(e);
			}
			long bas = System.nanoTime();
			int hedef = HEDEF_DK * DAKIKA;
			boolean hizli = true;
			while (true) {
				int t = sv.computeOnServer(s -> Mac.oyunSuresi());
				if (t >= hedef || sv.computeOnServer(s -> Mac.asama()) != Mac.Asama.OYUN) break;
				if (hizli) {
					try {
						sv.runOnServer(s -> {
							for (int i = 0; i < 100 && Mac.asama() == Mac.Asama.OYUN; i++) {
								try {
									tickServer.invoke(s, (BooleanSupplier) () -> false);
								} catch (ReflectiveOperationException e) {
									throw new RuntimeException(e);
								}
								if (mavi18) seviye18(s);
								k.tick(s);
							}
						});
					} catch (RuntimeException e) {
						yaz("hizli tick olmadi, normal: " + e);
						hizli = false;
					}
					c.waitTicks(1);
				} else {
					for (int i = 0; i < 20; i++) {
						c.waitTicks(1);
						sv.runOnServer(s -> {
							if (mavi18) seviye18(s);
							k.tick(s);
						});
					}
				}
			}
			yaz(String.format(Locale.ROOT, "gercek sure %.1f dk, oyun %s, asama %s, kazanan %s", (System.nanoTime() - bas) / 6e10,
					dk(sv.computeOnServer(s -> Mac.oyunSuresi())), sv.computeOnServer(s -> Mac.asama()), sv.computeOnServer(s -> Mac.kazanan())));
			sv.runOnServer(s -> k.ozet(s));
		}
		try {
			Path p = Path.of("minyon_denge_" + no + "_" + ad + ".txt").toAbsolutePath();
			Files.write(p, satirlar, StandardCharsets.UTF_8);
			System.out.println("[MDENGE] yazildi " + p);
		} catch (Exception e) {
			System.out.println("[MDENGE] yazilamadi " + e);
		}
	}

	private static void seviye18(MinecraftServer s) {
		for (ServerPlayer p : Mac.katilimcilar(s)) {
			PlayerState st = AbilityManager.durum(p);
			if (st != null && st.statlar != null) st.statlar.seviye = 18;
		}
	}

	/** Koridor yolu boyunca konum (blok, maviden). */
	private static double yolKonumu(List<Vec3> yol, double x, double z) {
		double enAz = Double.MAX_VALUE, sonuc = 0, birikim = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double abx = b.x - a.x, abz = b.z - a.z, uz = abx * abx + abz * abz, l = Math.sqrt(uz);
			double t = uz < 1e-6 ? 0 : Math.max(0, Math.min(1, ((x - a.x) * abx + (z - a.z) * abz) / uz));
			double px = a.x + abx * t - x, pz = a.z + abz * t - z, d = px * px + pz * pz;
			if (d < enAz) {
				enAz = d;
				sonuc = birikim + t * l;
			}
			birikim += l;
		}
		return sonuc;
	}

	private static double uzunluk(List<Vec3> yol) {
		double u = 0;
		for (int i = 0; i + 1 < yol.size(); i++) u += Math.hypot(yol.get(i + 1).x - yol.get(i).x, yol.get(i + 1).z - yol.get(i).z);
		return u;
	}

	private final class Kayit {
		final Map<String, List<Vec3>> yollar = new HashMap<>();
		final Map<String, Double> yapiKonum = new HashMap<>();
		Set<String> ayakta = new LinkedHashSet<>();
		final List<String> olaylar = new ArrayList<>();
		final Map<UUID, Vec3> oncekiKonum = new HashMap<>();
		final Map<String, Integer> takilmaYer = new HashMap<>();
		final Map<String, Integer> takilmaKoridor = new HashMap<>();
		int sinirTick, enCokMinyon;
		/** koridor+takım → [ölen minyon sayısı] (canlı listeden düşen) */
		final Map<String, int[]> olen = new HashMap<>();
		Set<UUID> oncekiCanli = new java.util.HashSet<>();
		final Map<UUID, String> minyonAnahtar = new HashMap<>();
		final Map<String, Integer> ilkCarpisma = new HashMap<>();

		Kayit(MinecraftServer s) {
			VadiNoktalari n = VadiNoktalari.get(s);
			for (String kor : VadiNoktalari.KORIDOR_ADLARI) {
				List<Vec3> y = n.koridor(kor);
				if (y == null || y.isEmpty()) continue; // tek koridorlu harita (ARAM)
				yollar.put(kor, y);
				yaz(String.format(Locale.ROOT, "koridor %s: %d nokta, uzunluk %.1f blok", kor, y.size(), uzunluk(y)));
			}
			ayakta = yapilar();
			for (VadiYapisi y : Yapilar.hepsi()) {
				if (y.koridor == null || !yollar.containsKey(y.koridor)) continue;
				double u = yolKonumu(yollar.get(y.koridor), y.getX(), y.getZ());
				yapiKonum.put(anahtar(y), u);
				yaz(String.format(Locale.ROOT, "yapi %s yol konumu %.1f (yoldan %.1f blok)", anahtar(y), u, 0.0));
			}
			yaz("yapi sayisi " + ayakta.size());
		}

		String anahtar(VadiYapisi y) {
			return y.takim() + "/" + (y.koridor == null ? "-" : y.koridor) + "/" + y.tur() + (y.koridor == null ? "@" + (int) y.getX() + "," + (int) y.getZ() : "");
		}

		Set<String> yapilar() {
			Set<String> l = new LinkedHashSet<>();
			for (VadiYapisi y : Yapilar.hepsi()) if (y.isAlive()) l.add(anahtar(y));
			return l;
		}

		void tick(MinecraftServer s) {
			int t = Mac.oyunSuresi();
			List<Minyon> canli = Minyonlar.canli();
			enCokMinyon = Math.max(enCokMinyon, canli.size());
			if (canli.size() >= Minyonlar.EN_FAZLA - 7) sinirTick++;
			// Ar-Ge 21: koridor başına ilk minyon çarpışması (bir minyonun hedefi rakip minyon)
			if (ilkCarpisma.size() < VadiNoktalari.KORIDOR_ADLARI.length) {
				for (Minyon m : canli) {
					if (m.hedef() instanceof Minyon r && !r.takim().equals(m.takim()) && !ilkCarpisma.containsKey(m.koridor)) {
						ilkCarpisma.put(m.koridor, t);
						double u = yolKonumu(yollar.get(m.koridor), m.getX(), m.getZ());
						olay(t, String.format(Locale.ROOT, "ILK CARPISMA %s yol %.0f / %.0f (%.1f sn)", m.koridor, u, uzunluk(yollar.get(m.koridor)), t / 20.0));
					}
				}
			}
			if (t % 20 == 0) {
				Set<String> simdi = yapilar();
				for (String a : ayakta) if (!simdi.contains(a)) olay(t, "DUSTU " + a);
				for (String a : simdi) if (!ayakta.contains(a)) olay(t, "DOGDU " + a);
				ayakta = simdi;
				// ölen minyonlar (koridor/takım)
				Set<UUID> su = new java.util.HashSet<>();
				for (Minyon m : canli) {
					su.add(m.getUUID());
					minyonAnahtar.putIfAbsent(m.getUUID(), m.koridor + "/" + m.takim());
				}
				for (UUID u : oncekiCanli) {
					if (!su.contains(u)) {
						olen.computeIfAbsent(minyonAnahtar.getOrDefault(u, "?"), x -> new int[1])[0]++;
						minyonAnahtar.remove(u);
					}
				}
				oncekiCanli = su;
			}
			if (t == YIK_DK * DAKIKA && !YIK.isEmpty()) {
				for (VadiYapisi y : new ArrayList<>(Yapilar.hepsi())) {
					if (y.isAlive() && YIK.contains(anahtar(y))) {
						y.kill(VadiBoyutu.seviye(s));
						olay(t, "ZORLA YIKILDI " + anahtar(y));
					}
				}
			}
			if (t % 600 == 0) takilma(canli);
			if (t % DAKIKA == 0) cephe(s, t, canli);
		}

		void olay(int t, String s) {
			String satir = dk(t) + " " + s;
			olaylar.add(satir);
			yaz(satir);
		}

		void takilma(List<Minyon> canli) {
			for (Minyon m : canli) {
				Vec3 once = oncekiKonum.get(m.getUUID());
				if (once != null && m.hedef() == null && once.distanceTo(m.position()) < 1.5) {
					String yer = m.koridor + "/" + m.takim() + " @" + (int) Math.floor(m.getX() / 4) * 4 + "," + (int) Math.floor(m.getZ() / 4) * 4;
					if (takilmaYer.values().stream().mapToInt(Integer::intValue).sum() < 6) takilmaTeshis(m);
					takilmaYer.merge(yer, 1, Integer::sum);
					takilmaKoridor.merge(m.koridor + "/" + m.takim(), 1, Integer::sum);
				}
			}
			oncekiKonum.clear();
			for (Minyon m : canli) oncekiKonum.put(m.getUUID(), m.position());
		}

		/** Takılan minyonun ayrıntısı: konum, sıradaki yol noktası, yol bulucu, çevresinin sütunları (en üst dolu blok). */
		void takilmaTeshis(Minyon m) {
			ServerLevel lv = (ServerLevel) m.level();
			Vec3 n = m.siradakiNokta();
			var nav = m.getNavigation();
			var yol = nav.getPath();
			yaz(String.format(Locale.ROOT, "  teshis %s/%s pos=(%.2f,%.2f,%.2f) yolIndeks=%d/%d sonraki=(%.1f,%.1f,%.1f) navBitti=%s yol=%s hiz=(%.3f,%.3f)",
					m.koridor, m.takim(), m.getX(), m.getY(), m.getZ(), m.yolIndeks(), m.yolUzunlugu(), n.x, n.y, n.z, nav.isDone(),
					yol == null ? "yok" : (yol.getNodeCount() + " dugum, hedefe=" + yol.canReach() + " son=" + yol.getTarget()),
					m.getDeltaMovement().x, m.getDeltaMovement().z));
			int bx = (int) Math.floor(m.getX()), bz = (int) Math.floor(m.getZ()), by = (int) Math.floor(m.getY());
			for (int dz = -3; dz <= 3; dz++) {
				StringBuilder sb = new StringBuilder("    z=" + (bz + dz) + ":");
				for (int dx = -3; dx <= 3; dx++) {
					StringBuilder h = new StringBuilder();
					for (int dy = -1; dy <= 2; dy++) {
						var st = lv.getBlockState(new net.minecraft.core.BlockPos(bx + dx, by + dy, bz + dz));
						String a = st.isAir() ? "." : st.is(net.minecraft.world.level.block.Blocks.BARRIER) ? "B"
								: st.getBlock().getDescriptionId().contains("slab") ? "s" : st.getBlock().getDescriptionId().contains("stairs") ? "t"
								: st.getCollisionShape(lv, new net.minecraft.core.BlockPos(bx + dx, by + dy, bz + dz)).isEmpty() ? "," : "#";
						h.append(a);
					}
					sb.append(' ').append(h);
				}
				yaz(sb.toString());
			}
		}

		void cephe(MinecraftServer s, int t, List<Minyon> canli) {
			StringBuilder sb = new StringBuilder(dk(t) + " minyon " + canli.size());
			for (String kor : VadiNoktalari.KORIDOR_ADLARI) {
				List<Vec3> y = yollar.get(kor);
				double maviOn = -1, kirmiziOn = 1e9;
				int nm = 0, nk = 0;
				for (Minyon m : canli) {
					if (!kor.equals(m.koridor)) continue;
					double u = yolKonumu(y, m.getX(), m.getZ());
					if (m.mavi()) {
						nm++;
						maviOn = Math.max(maviOn, u);
					} else {
						nk++;
						kirmiziOn = Math.min(kirmiziOn, u);
					}
				}
				sb.append(String.format(Locale.ROOT, " | %s M%d@%s K%d@%s", kor, nm, nm == 0 ? "-" : String.format(Locale.ROOT, "%.0f", maviOn), nk,
						nk == 0 ? "-" : String.format(Locale.ROOT, "%.0f", kirmiziOn)));
			}
			sb.append(String.format(Locale.ROOT, " | ustunluk M%.2f K%.2f", Minyonlar.seviyeUstunlugu(Takimlar.MAVI), Minyonlar.seviyeUstunlugu(Takimlar.KIRMIZI)));
			ServerLevel lv = VadiBoyutu.seviye(s);
			for (Nexus x : lv.getEntitiesOfClass(Nexus.class, new AABB(-300, -64, -300, 500, 320, 500), e -> true)) {
				sb.append(String.format(Locale.ROOT, " | nexus %s %.0f", x.getTeam() == null ? "?" : x.getTeam().getName(), x.getHealth()));
			}
			yaz(sb.toString());
		}

		void ozet(MinecraftServer s) {
			yaz("--- OZET ---");
			yaz("en cok minyon " + enCokMinyon + ", sinira (" + (Minyonlar.EN_FAZLA - 7) + "+) dayanan tick " + sinirTick);
			for (String o : olaylar) yaz("olay " + o);
			yaz("ayakta kalan: " + ayakta);
			yaz("olen minyon (koridor/takim): ");
			olen.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> yaz("  " + e.getKey() + " " + e.getValue()[0]));
			yaz("takilma (hedefsiz, 30 sn'de <1.5 blok) koridor/takim: " + takilmaKoridor);
			takilmaYer.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(15)
					.forEach(e -> yaz("  takilma yeri " + e.getKey() + " x" + e.getValue()));
		}
	}
}
