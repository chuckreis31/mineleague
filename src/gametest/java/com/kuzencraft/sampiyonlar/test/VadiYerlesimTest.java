package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Gecitler;
import com.kuzencraft.sampiyonlar.mac.HaritaKoruma;
import com.kuzencraft.sampiyonlar.mac.NexusEngeli;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlaniSunucu;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Ar-Ge 13 aşama A: Vadi'nin gerçek dünyaya yerleşimi. (1) Çeviri: köken ≠ 0'da üs, nexus, kule (menzil şeridi aynı), kamp,
 * koridor, çukur ve türbe dünyaya doğru kayar, yerele geri döner; köken 0'da (ayrı boyut) erişiciler aynı nesneyi döndürür.
 * (2) {@link VadiAlani}: ana dünyaya yerleştirilmiş Vadi'nin kutusunun içi/dışı, Vadi boyutunun tamamı; json'a yazılıp geri
 * okunur; istemci alan paketini alır. (3) Alan kuralları alan dışında dünyayı etkilemez: koruma, patlama, geçit camı, nexus
 * engeli, düşman mob (vanilya ve başka modun: ad alanından bağımsız).
 */
@Katman(Katman.HIZLI)
public class VadiYerlesimTest extends TestTabani {
	/** Ana dünyadaki test yerleşimi: düz dünyanın zemini (y -61) yerel y 10'a denk. */
	private static final VadiYerlesimi YER = new VadiYerlesimi("minecraft:overworld", 400, -71, 0);

	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli(); // setin hazır harita tanımı (ozgun: yok, atlanır)
		c = context;
		ceviri();
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			alan();
			kurallar();
		}
		bitir("Vadi yerleşimi");
	}

	private static boolean yakin(double a, double b) {
		return Math.abs(a - b) < 1.0E-9;
	}

	/** Saf çeviri (sunucusuz). */
	private void ceviri() {
		VadiYerlesimi y = new VadiYerlesimi("minecraft:overworld", 1000, 5, -2000);
		VadiNoktalari yerel = VadiNoktalari.vadiHaritasi();
		VadiNoktalari n = VadiNoktalari.vadiHaritasi();
		n.yerlesimAyarla(y);

		VadiNoktalari.Us m = n.us(Takimlar.MAVI);
		kontrol("üs mavi dünyaya kayar", m.x + "," + m.y + "," + m.z + " yaw " + m.yaw,
				yakin(m.x, yerel.mavi.x + 1000) && yakin(m.y, yerel.mavi.y + 5) && yakin(m.z, yerel.mavi.z - 2000) && m.yaw == yerel.mavi.yaw);
		kontrol("alan yerel kalır", n.mavi.x, yakin(n.mavi.x, yerel.mavi.x));
		VadiNoktalari.Us geri = n.yerele(m);
		kontrol("üs yerele döner", geri.x + "," + geri.z, yakin(geri.x, yerel.mavi.x) && yakin(geri.y, yerel.mavi.y) && yakin(geri.z, yerel.mavi.z));
		VadiNoktalari.Us nk = n.nexus(Takimlar.KIRMIZI), nkY = yerel.nexus(Takimlar.KIRMIZI);
		kontrol("nexus kırmızı", nk.x + "," + nk.z, yakin(nk.x, nkY.x + 1000) && yakin(nk.y, nkY.y + 5) && yakin(nk.z, nkY.z - 2000));

		List<VadiNoktalari.YapiNoktasi> yd = n.yapilar(), yy = yerel.yapilar();
		boolean yapiTamam = yd.size() == yy.size() && !yd.isEmpty();
		for (int i = 0; yapiTamam && i < yd.size(); i++) {
			VadiNoktalari.YapiNoktasi a = yd.get(i), b = yy.get(i);
			yapiTamam = yakin(a.x, b.x + 1000) && yakin(a.z, b.z - 2000) && a.tur.equals(b.tur) && a.takim.equals(b.takim)
					&& java.util.Objects.equals(a.menzil, b.menzil) && java.util.Arrays.equals(a.serit, b.serit);
		}
		kontrol("kuleler (" + yd.size() + ") kayar, menzil/şerit aynı", yapiTamam ? 1 : 0, yapiTamam);

		List<VadiNoktalari.KampNoktasi> kd = n.kamplar(), ky = yerel.kamplar();
		boolean kampTamam = kd.size() == ky.size() && !kd.isEmpty();
		for (int i = 0; kampTamam && i < kd.size(); i++) {
			VadiNoktalari.KampNoktasi a = kd.get(i), b = ky.get(i);
			kampTamam = yakin(a.x, b.x + 1000) && yakin(a.z, b.z - 2000) && a.tur.equals(b.tur) && (b.y == null ? a.y == null : yakin(a.y, b.y + 5));
		}
		kontrol("kamplar (" + kd.size() + ") kayar (y dahil)", kampTamam ? 1 : 0, kampTamam);

		boolean koridorTamam = true;
		for (String ad : VadiNoktalari.KORIDOR_ADLARI) {
			List<Vec3> d = n.koridor(ad), l = yerel.koridor(ad);
			koridorTamam &= d.size() == l.size() && !d.isEmpty();
			for (int i = 0; koridorTamam && i < d.size(); i++) koridorTamam = yakin(d.get(i).x, l.get(i).x + 1000) && yakin(d.get(i).z, l.get(i).z - 2000);
		}
		kontrol("koridorlar kayar", koridorTamam ? 1 : 0, koridorTamam);

		VadiNoktalari.Us ej = n.ejderCukuru(), ejY = yerel.ejderCukuru(), bt = n.baronTurbesi(), btY = yerel.baronTurbesi();
		kontrol("ejder çukuru ve baron türbesi kayar", ej.x + "," + ej.y + "," + ej.z,
				yakin(ej.x, ejY.x + 1000) && yakin(ej.y, ejY.y + 5) && yakin(ej.z, ejY.z - 2000) && yakin(bt.x, btY.x + 1000) && yakin(bt.z, btY.z - 2000));
		kontrol("hazır harita yerleşince de tanınır (vadiMi)", n.vadiMi(), n.vadiMi());

		VadiYerlesimi ay = n.alanYerlesimi();
		BlockPos usBlok = BlockPos.containing(m.x, m.y, m.z);
		kontrol("alan yerleşimi ve kutusu üssü kapsar", ay, ay != null && ay.equals(y) && ay.alan().isInside(usBlok));
		BlockPos p = new BlockPos(17, 11, -40);
		kontrol("VadiYerlesimi dünyaya/yerele", y.dunyaya(p), y.dunyaya(p).equals(new BlockPos(1017, 16, -2040)) && y.yerele(y.dunyaya(p)).equals(p));

		// Ayrı boyut: köken 0, erişiciler aynı nesneyi döndürür (davranış eskisiyle bit bit aynı)
		VadiNoktalari ab = VadiNoktalari.vadiHaritasi();
		ab.boyut = VadiYerlesimi.AYRI_BOYUT.dunya();
		ab.kamplar = new java.util.ArrayList<>(List.of(new VadiNoktalari.KampNoktasi("kurtlar", 1, 2)));
		kontrol("ayrı boyut: aynı nesne (üs, kamp listesi)", ab.us(Takimlar.MAVI) == ab.mavi && ab.kamplar() == ab.kamplar,
				ab.us(Takimlar.MAVI) == ab.mavi && ab.kamplar() == ab.kamplar);
		kontrol("ayrı boyut: alan yerleşimi AYRI_BOYUT", ab.alanYerlesimi(), VadiYerlesimi.AYRI_BOYUT.equals(ab.alanYerlesimi()));
		VadiNoktalari eski = VadiNoktalari.vadiHaritasi(); // boyut null: elle ana dünyaya işaretli eski harita
		kontrol("eski harita: alan yok", String.valueOf(eski.alanYerlesimi()), eski.alanYerlesimi() == null);
	}

	/** Sunucuda/istemcide alan: içinde / dışında, json'a yazılıp okunur, paket istemciye gider. */
	private void alan() {
		s.runOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.vadiHaritasi();
			n.yerlesimAyarla(YER);
			VadiNoktalari.kaydet(sv, n);
			VadiNoktalari.unut(); // diskten yeniden okusun
		});
		String okunan = s.computeOnServer(sv -> {
			VadiNoktalari n = VadiNoktalari.get(sv);
			return n.kx + "," + n.ky + "," + n.kz + " " + n.boyut + " " + n.yerlestirildi + " us " + n.us(Takimlar.MAVI).x;
		});
		kontrol("json: köken, boyut, yerleşti okunur", okunan, okunan.equals("400,-71,0 minecraft:overworld true us "
				+ (400 + VadiNoktalari.vadiHaritasi().mavi.x)));

		String sunucu = s.computeOnServer(sv -> {
			ServerLevel o = sv.overworld();
			return VadiAlani.dunyasi(o) + " " + VadiAlani.icinde(o, new BlockPos(450, -61, 50)) + " " + VadiAlani.icinde(o, new BlockPos(0, -61, 0))
					+ " " + VadiAlani.icinde(o, new BlockPos(450, 100, 50)) + " " + VadiAlani.yatayIcinde(o, 450, 50)
					+ " " + VadiAlani.ayriBoyut(o) + " " + VadiAlani.dunyasi(sv.getLevel(Level.NETHER));
		});
		kontrol("sunucu: dünyası, içi, dışı, kutunun üstü (3B dış, yatay iç), ayrı değil, nether değil", sunucu,
				sunucu.equals("true true false false true false false"));
		// Maske (Ar-Ge 13): kutunun içindeki boş KD / GB köşeleri Vadi değil; üsler, orta, taşınan geyik Vadi
		String maske = s.computeOnServer(sv -> {
			ServerLevel o = sv.overworld();
			StringBuilder b = new StringBuilder();
			// Çerçevenin maskede olmayan köşeleri (SR: boş KD (230,-74) ve GB (-54,210); Iron Vale kare, hepsi maskede: köşe yok)
			var cer = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir().cerceve();
			int bosKose = 0;
			for (int[] k : new int[][] {{cer.minX() + 2, cer.minZ() + 2}, {cer.maxX() - 2, cer.minZ() + 2}, {cer.minX() + 2, cer.maxZ() - 2},
					{cer.maxX() - 2, cer.maxZ() - 2}}) {
				if (VadiYerlesimi.maskede(k[0], k[1])) continue;
				BlockPos p = YER.dunyaya(new BlockPos(k[0], 10, k[1]));
				String r = "" + YER.alan().isInside(p) + VadiAlani.icinde(o, p) + VadiAlani.yatayIcinde(o, p.getX() + 0.5, p.getZ() + 0.5);
				if (!r.equals("truefalsefalse")) b.append("kose(").append(k[0]).append(',').append(k[1]).append(")=").append(r).append(' ');
				bosKose++;
			}
			// Üsler, harita ortası ve kamplar Vadi (SR'de ayrıca yamanın taşıdığı geyik -6,194; kampların arasında)
			var t = com.kuzencraft.sampiyonlar.mac.HaritaTanimi.hazir();
			List<double[]> ic = new java.util.ArrayList<>();
			ic.add(new double[] {t.us("mavi").x, t.us("mavi").z});
			ic.add(new double[] {t.us("kirmizi").x, t.us("kirmizi").z});
			ic.add(new double[] {TestHaritasi.merkezX(), TestHaritasi.merkezZ()});
			for (var k : t.kamplar()) ic.add(new double[] {k.x, k.z});
			for (double[] k : ic) if (!VadiYerlesimi.maskede((int) Math.floor(k[0]), (int) Math.floor(k[1]))) b.append("disarida(").append(k[0]).append(',').append(k[1]).append(") ");
			return b.toString() + "bosKose=" + bosKose;
		});
		kontrol("maske: bos koseler kutuda ama Vadi degil; usler, orta, kamplar Vadi", maske, maske.startsWith("bosKose="));
		String boyut = s.computeOnServer(sv -> {
			ServerLevel v = VadiBoyutu.seviye(sv);
			return v == null ? "yok" : VadiAlani.icinde(v, new BlockPos(5000, 200, -5000)) + " " + VadiAlani.ayriBoyut(v)
					+ " " + VadiYerlesimi.AYRI_BOYUT.equals(VadiAlani.yerlesim(v));
		});
		kontrol("Vadi boyutu hep içinde (eski davranış)", boyut, boyut.equals("yok") || boyut.equals("true true true"));

		boolean geldi = false;
		for (int t = 0; t < 100 && !geldi; t++) {
			geldi = c.computeOnClient(mc -> YER.equals(VadiAlani.istemciYerlesimi()));
			if (!geldi) c.waitTick();
		}
		kontrol("istemci alan paketini aldı", geldi, geldi);
		String istemci = c.computeOnClient(mc -> VadiAlani.icinde(mc.level, new BlockPos(450, -61, 50)) + " "
				+ VadiAlani.icinde(mc.level, new BlockPos(0, -61, 0)));
		kontrol("istemci: içi / dışı", istemci, istemci.equals("true false"));
	}

	/** Alan kuralları alanda işler, dışarıda dünyayı etkilemez. */
	private void kurallar() {
		BlockPos ic = new BlockPos(450, -58, 50), dis = new BlockPos(100, -58, 50);
		String koruma = s.computeOnServer(sv -> HaritaKoruma.korunur(sv.overworld(), ic) + " " + HaritaKoruma.korunur(sv.overworld(), dis)
				+ " " + HaritaKoruma.korunur(sv.overworld(), ic.above(200)));
		kontrol("koruma: alan (sütun) içi korunur, dışı korunmaz", koruma, koruma.equals("true false true"));

		// Patlama: alandaki taş kalır, dışarıdaki kırılır
		s.runOnServer(sv -> {
			ServerLevel o = sv.overworld();
			for (BlockPos p : new BlockPos[] {ic, dis}) {
				o.getChunk(p.getX() >> 4, p.getZ() >> 4);
				o.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
			}
		});
		s.runOnServer(sv -> {
			ServerLevel o = sv.overworld();
			for (BlockPos p : new BlockPos[] {ic, dis}) o.explode(null, p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 4.0F, Level.ExplosionInteraction.TNT);
		});
		c.waitTicks(2);
		String patlama = s.computeOnServer(sv -> sv.overworld().getBlockState(ic).is(Blocks.STONE) + " " + sv.overworld().getBlockState(dis).is(Blocks.STONE));
		kontrol("patlama: alandaki taş kalır, dışarıdaki kırılır", patlama, patlama.equals("true false"));

		// Geçit camı: yerel kutu yerleşimle kayar; eski (yerel) yerindeki cam dünyada sıradan cam
		Gecitler.Gecit g = Gecitler.gecitler()[0];
		BlockPos camYerel = new BlockPos(g.x0(), g.y0(), g.z0()), cam = YER.dunyaya(camYerel);
		String gecit = s.computeOnServer(sv -> {
			ServerLevel o = sv.overworld();
			var st = Blocks.GLASS.defaultBlockState();
			return Gecitler.gecitTakimi(o, cam, st) + " " + Gecitler.gecitTakimi(o, camYerel, st) + " " + Gecitler.kutuda(o, cam);
		});
		kontrol("geçit: kaymış kutuda mavi, yerel yerinde değil", gecit, gecit.equals(g.takim() + " null true"));

		// Nexus engeli: yapı dünyada kaymış yerde bulunur
		NexusEngeli.Yapi yerelYapi = NexusEngeli.yapilar().get(0);
		String nexus = s.computeOnServer(sv -> {
			NexusEngeli.Yapi y = NexusEngeli.yakin(sv.overworld(), yerelYapi.x() + 400, yerelYapi.z());
			return y == null ? "yok" : y.x() + "," + y.z() + "," + y.zemin();
		});
		kontrol("nexus engeli: dünyadaki yapı", nexus, nexus.equals((yerelYapi.x() + 400) + "," + yerelYapi.z() + "," + (yerelYapi.zemin() - 71)));

		// Vanilya düşman mob: alanda kaldırılır, dışarıda kalır (parçalar zorla yüklü: oyuncudan uzakta varlık yüklenmez)
		s.runCommand("forceload add " + ic.getX() + " " + ic.getZ());
		s.runCommand("forceload add " + dis.getX() + " " + dis.getZ());
		bekle(100, sv -> sv.overworld().isPositionEntityTicking(ic) && sv.overworld().isPositionEntityTicking(dis));
		int once = s.computeOnServer(sv -> VadiAlaniSunucu.kaldirilanMob), tasOnce = s.computeOnServer(sv -> VadiAlaniSunucu.tasinanMob);
		// Oyuncu alanın içindeki zombilerin yanına (uzakta adsız düşman doğal yolla hemen kaybolur: kuralın kendisi ölçülsün)
		s.runCommand(String.format(java.util.Locale.ROOT, "tp @a %d %d %d", ic.getX() - 6, ic.getY() + 3, ic.getZ()));
		c.waitTicks(5);
		List<Zombie> zombiler = s.computeOnServer(sv -> {
			ServerLevel o = sv.overworld();
			List<Zombie> r = new java.util.ArrayList<>();
			BlockPos[] yerler = {ic.above(3), dis.above(3), ic.above(3).east(2), dis.above(3).east(2), ic.above(3).south(2), ic.above(3).north(2)};
			for (int i = 0; i < yerler.length; i++) {
				// 2, 3, 5: başka bir modun düşman mobu (minecraft dışı ad alanı; Vadi kalkanı §5: ad alanından bağımsız)
				Zombie z = (i == 0 || i == 1 || i == 4 ? EntityTypes.ZOMBIE : YabanciTestModu.ZOMBI).create(o, EntitySpawnReason.COMMAND);
				z.snapTo(yerler[i].getX() + 0.5, yerler[i].getY(), yerler[i].getZ() + 0.5, 0, 0);
				if (i < 4) z.setPersistenceRequired(); // dışarıdakiler kaybolmasın; içerideki kalıcılar (F16) taşınır
				o.addFreshEntity(z);
				r.add(z);
			}
			return r;
		});
		// Taşıma hedef parçasının (varlıklarıyla) yüklenmesini bekler
		bekle(200, sv -> VadiAlaniSunucu.tasinanMob - tasOnce >= 2);
		String mob = s.computeOnServer(sv -> {
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < zombiler.size(); i++) {
				Zombie z = zombiler.get(i);
				var neden = z.getRemovalReason();
				boolean sag = neden == null || neden == net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK;
				sb.append(sag ? (VadiAlani.yatayIcinde(sv.overworld(), z.getX(), z.getZ()) ? "icerde" : "disarda") : "kaldirildi").append(' ');
			}
			return sb + "kaldirilan " + (VadiAlaniSunucu.kaldirilanMob - once) + " tasinan " + (VadiAlaniSunucu.tasinanMob - tasOnce);
		});
		kontrol("mob: alandaki adsız zombi ve modlu zombi kaldırıldı, kalıcılar (F16) alanın dışına taşındı, dışarıdakiler kaldı", mob,
				mob.equals("disarda disarda disarda disarda kaldirildi kaldirildi kaldirilan 2 tasinan 2"));
	}
}
