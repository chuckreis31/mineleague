package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiYerlesimi;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.phys.AABB;

/**
 * Vadi'de yabancı yaratık yok (Ar-Ge 18 F: maçta Vadi'de dolaşan iskelet atlar). Yerleştirilmiş Vadi'de gerçek fırtına
 * ({@code ServerLevel.tickThunder}) iskelet tuzağı doğuramaz (alanın dışında doğurur), eski tuzak açılmaz, yıldırım dönüşümü
 * olmaz, alana yeni eklenen hayvan / modlu yaratık doğmaz, korunan yeni gelen (tüccar) dışarı taşınır, sahipli hayvan silinmez.
 * Maç başlarken alanda kalanlar hedef olamaz ve taşınır / silinir, sonradan yürüyüp giren de. Ayrı Vadi boyutunda da doğmaz.
 */
public class VadiYaratikTest extends TestTabani {
	private static final VadiYerlesimi YER = new VadiYerlesimi("minecraft:overworld", 400, -71, 0);
	private static final BlockPos IC = new BlockPos(450, -60, 50), DIS = new BlockPos(100, -60, 50);

	/** Yerleşimden önce konanlar (maçta bulunacak "kalanlar"). */
	private record Kalan(SkeletonHorse at, SkeletonHorse tuzakciAti, SkeletonHorse uykudaTuzak, Mob inek, Mob kurt, Mob yarasa, Mob domuz) {}

	@Override
	public void runTest(ClientGameTestContext context) {
		TumTestler.haritaTanimiGerekli(); // setin hazır harita tanımı (ozgun: yok, atlanır)
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			s.runCommand("gamemode creative @a");
			s.runCommand("difficulty hard");
			s.runCommand("gamerule spawn_mobs true"); // iskelet tuzağının vanilya koşulu
			s.runCommand(String.format(Locale.ROOT, "forceload add %d %d %d %d", IC.getX() - 20, IC.getZ() - 20, IC.getX() + 20, IC.getZ() + 20));
			s.runCommand(String.format(Locale.ROOT, "forceload add %d %d %d %d", DIS.getX() - 20, DIS.getZ() - 20, DIS.getX() + 20, DIS.getZ() + 20));
			// Tuzaktan uzakta (10 blok) ama yakında (uzaktaki adsız düşman kendiliğinden kaybolur)
			s.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 20", IC.getX() + 2, IC.getY(), IC.getZ() - 14));
			kontrol("parcalar hazir", true, bekle(200, sv -> sv.overworld().isPositionEntityTicking(IC) && sv.overworld().isPositionEntityTicking(DIS)) >= 0);

			Kalan k = s.computeOnServer(VadiYaratikTest::kalanlar);
			s.runOnServer(sv -> {
				VadiNoktalari n = VadiNoktalari.vadiHaritasi();
				n.yerlesimAyarla(YER);
				VadiNoktalari.kaydet(sv, n);
			});
			macYok(k);
			firtina();
			tuzakAcilmaz(k);
			mac(k);
			ayriBoyut();
		}
		bitir("Vadi'de yaratık");
	}

	private static <T extends Mob> T yarat(ServerLevel l, EntityType<T> tur, double x, double y, double z) {
		T m = tur.create(l, EntitySpawnReason.EVENT);
		m.snapTo(x, y, z, 0, 0);
		return m;
	}

	private static Kalan kalanlar(MinecraftServer sv) {
		ServerLevel l = sv.overworld();
		double x = IC.getX() + 0.5, y = IC.getY(), z = IC.getZ() + 0.5;
		SkeletonHorse at = yarat(l, EntityTypes.SKELETON_HORSE, x, y, z);
		SkeletonHorse tuzakci = yarat(l, EntityTypes.SKELETON_HORSE, x + 3, y, z);
		tuzakci.setTamed(true); // açılmış tuzağın atları: evcil + kalıcı, sahipsiz
		tuzakci.setPersistenceRequired();
		SkeletonHorse uykuda = yarat(l, EntityTypes.SKELETON_HORSE, x + 6, y, z + 8);
		uykuda.setTrap(true);
		Mob inek = yarat(l, EntityTypes.COW, x - 3, y, z);
		var kurt = yarat(l, EntityTypes.WOLF, x - 6, y, z);
		kurt.tame(oyuncu(sv));
		Mob yarasa = yarat(l, EntityTypes.BAT, x - 3, y, z + 4);
		yarasa.setPersistenceRequired(); // doğal kaybolmasın; kalıcı olduğu için silinmez, taşınır
		Mob domuz = yarat(l, EntityTypes.PIG, x - 8, y, z + 6);
		for (Mob m : List.of(at, tuzakci, inek, kurt, domuz)) m.setNoAi(true);
		for (Mob m : List.of(at, tuzakci, uykuda, inek, kurt, yarasa, domuz)) l.addFreshEntity(m);
		return new Kalan(at, tuzakci, uykuda, inek, kurt, yarasa, domuz);
	}

	private static boolean sag(Entity e) {
		return e.getRemovalReason() == null || !e.getRemovalReason().shouldDestroy();
	}

	private static boolean disarida(Entity e) {
		return sag(e) && !VadiAlani.icinde(e);
	}

	/** Maç yokken: yeni yaratık doğmaz; alanda duranlara dokunulmaz. */
	private void macYok(Kalan k) {
		List<Mob> yeni = new ArrayList<>();
		String eklenen = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			double x = IC.getX() + 0.5, y = IC.getY(), z = IC.getZ() + 12.5;
			SkeletonHorse tuzak = yarat(l, EntityTypes.SKELETON_HORSE, x, y, z);
			tuzak.setTrap(true);
			Mob inek = yarat(l, EntityTypes.COW, x + 2, y, z);
			Mob modlu = yarat(l, YabanciTestModu.ZOMBI, x + 4, y, z);
			Mob disInek = yarat(l, EntityTypes.COW, DIS.getX(), DIS.getY(), DIS.getZ());
			Mob tuccar = yarat(l, EntityTypes.WANDERING_TRADER, x + 6, y, z); // olay: tüccar kalıcı sayılır, silinmez
			var papagan = yarat(l, EntityTypes.PARROT, x + 8, y, z); // sahipli: olduğu gibi kalır
			papagan.tame(oyuncu(sv));
			yeni.addAll(List.of(tuccar, papagan, disInek));
			return l.addFreshEntity(tuzak) + " " + l.addFreshEntity(inek) + " " + l.addFreshEntity(modlu) + " " + l.addFreshEntity(disInek)
					+ " " + l.addFreshEntity(tuccar) + " " + l.addFreshEntity(papagan);
		});
		kontrol("mac yok: tuzak, inek, modlu yaratik alanda dogmaz; disaridaki inek, korunanlar eklenir", eklenen,
				eklenen.equals("false false false true true true"));
		int t = bekle(300, sv -> disarida(yeni.get(0)));
		kontrol("mac yok: yeni gelen tuccar alanin disina tasinir (tick)", t, t >= 0);
		String duran = s.computeOnServer(sv -> VadiAlani.icinde(k.at()) + " " + VadiAlani.icinde(k.inek()) + " " + VadiAlani.icinde(k.kurt())
				+ " " + (sag(yeni.get(1)) && VadiAlani.icinde(yeni.get(1))) + " " + sag(yeni.get(2))
				+ " hedef=" + KitleKontrol.dusmanMi(oyuncu(sv), k.at()));
		kontrol("mac yok: duranlar ve sahipli papagan yerinde, hedef kurali eskisi", duran, duran.equals("true true true true true hedef=true"));

		String donusum = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			Mob dis = yarat(l, EntityTypes.PIG, DIS.getX() + 4, DIS.getY(), DIS.getZ());
			l.addFreshEntity(dis);
			for (Mob m : List.of(k.domuz(), dis)) {
				LightningBolt b = EntityTypes.LIGHTNING_BOLT.create(l, EntitySpawnReason.EVENT);
				b.snapTo(m.position());
				m.thunderHit(l, b);
				m.clearFire();
				m.setHealth(m.getMaxHealth());
			}
			return "ic=" + (sag(k.domuz()) ? "domuz" : "donustu") + " dis=" + (sag(dis) ? "domuz" : "donustu");
		});
		kontrol("yildirim donusumu alanda yok, disarida var", donusum, donusum.equals("ic=domuz dis=donustu"));
	}

	/** Gerçek {@code tickThunder}: tuzak denk gelene dek (zararsız yıldırım = tuzak) aynı parçada tekrarlanır. */
	private void firtina() {
		s.runCommand("weather thunder 6000");
		s.runOnServer(sv -> {
			sv.overworld().setRainLevel(1);
			sv.overworld().setThunderLevel(1);
		});
		for (BlockPos p : new BlockPos[] {IC, DIS}) {
			boolean icte = p == IC;
			String sonuc = s.computeOnServer(sv -> {
				ServerLevel l = sv.overworld();
				var parca = l.getChunkAt(p);
				AABB kutu = new AABB(p).inflate(40, 60, 40);
				List<SkeletonHorse> once = l.getEntitiesOfClass(SkeletonHorse.class, kutu);
				for (int tur = 0; tur < 4000; tur++) {
					for (int i = 0; i < 10_000; i++) l.tickThunder(parca);
					boolean tuzak = false;
					for (LightningBolt b : l.getEntitiesOfClass(LightningBolt.class, kutu)) {
						// zararsız yıldırım yalnız tuzakta; ötekiler test varlıklarını yakmasın
						tuzak |= gorsel(b);
						b.discard();
					}
					if (!tuzak) continue;
					List<SkeletonHorse> yeni = new ArrayList<>(l.getEntitiesOfClass(SkeletonHorse.class, kutu));
					yeni.removeAll(once);
					yeni.forEach(Entity::discard);
					return yeni.isEmpty() ? "at yok" : "at var";
				}
				return "tuzak denk gelmedi";
			});
			kontrol("firtina: iskelet tuzagi " + (icte ? "alanda dogmaz" : "disarida dogar"), sonuc, sonuc.equals(icte ? "at yok" : "at var"));
		}
		s.runCommand("weather clear");
	}

	private static boolean gorsel(LightningBolt b) {
		try {
			var alan = LightningBolt.class.getDeclaredField("visualOnly");
			alan.setAccessible(true);
			return alan.getBoolean(b);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	/** Yerleşimden önce kalmış tuzağa oyuncu yaklaşır: binici ve at çıkmaz, tuzak kalkar. */
	private void tuzakAcilmaz(Kalan k) {
		s.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 20", IC.getX() + 6, IC.getY(), IC.getZ() + 4));
		bekle(100, sv -> !sag(k.uykudaTuzak()) || !k.uykudaTuzak().isTrap());
		c.waitTicks(3);
		String sonuc = s.computeOnServer(sv -> {
			AABB kutu = new AABB(IC).inflate(40, 20, 40);
			return "tuzak=" + sag(k.uykudaTuzak()) + " at=" + sv.overworld().getEntitiesOfClass(SkeletonHorse.class, kutu).size()
					+ " iskelet=" + sv.overworld().getEntitiesOfClass(Skeleton.class, kutu).size();
		});
		kontrol("eski tuzak acilmaz", sonuc, sonuc.equals("tuzak=false at=2 iskelet=0"));
		s.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d 0 20", IC.getX(), IC.getY(), IC.getZ() - 7));
		c.waitTicks(20);
		c.takeScreenshot(ekranOnEki + "mac-oncesi");
	}

	/** Maç: kalanlar hedef değildir ve temizlenir; sonradan giren de. */
	private void mac(Kalan k) {
		s.runCommand("gamemode survival @a");
		s.runOnServer(sv -> com.kuzencraft.sampiyonlar.network.ModNetworking.sec(oyuncu(sv), "kasif"));
		c.waitTicks(3);
		String hedef = s.computeOnServer(sv -> {
			ServerPlayer p = oyuncu(sv);
			String once = hedefler(p, k.at());
			Takimlar.katil(p, Takimlar.MAVI);
			String hata = Mac.baslat(sv); // seçim: süpürme sonraki saniyede, hedef kuralı hemen
			return "once=" + once + " baslat=" + hata + " at=" + hedefler(p, k.at()) + " evcilAt=" + hedefler(p, k.tuzakciAti())
					+ " kurtDost=" + KitleKontrol.dostMu(p, k.kurt());
		});
		kontrol("mac: alandaki yaratik yetenek / normal vurus / nisan hedefi degil", hedef,
				hedef.startsWith("once=true/") && hedef.endsWith("baslat=null at=false/false/false evcilAt=false/false/false kurtDost=false"));

		List<Mob> tasinacak = List.of(k.at(), k.tuzakciAti(), k.inek(), k.kurt(), k.domuz(), k.yarasa());
		int t = bekle(700, sv -> tasinacak.stream().allMatch(VadiYaratikTest::disarida));
		String yerler = s.computeOnServer(sv -> {
			StringBuilder b = new StringBuilder();
			for (Mob m : tasinacak) b.append(m.getType().toShortString()).append(disarida(m) ? "=disarida " : "=HATA ");
			return b.toString();
		});
		kontrol("mac basi: kalanlar alanin disina tasindi (" + yerler + ")", t, t >= 0);

		List<Mob> giren = s.computeOnServer(sv -> {
			ServerLevel l = sv.overworld();
			Mob inek = yarat(l, EntityTypes.COW, DIS.getX(), DIS.getY(), DIS.getZ() + 4);
			Mob balik = yarat(l, EntityTypes.COD, DIS.getX(), DIS.getY(), DIS.getZ() + 6);
			inek.setNoAi(true);
			balik.setNoAi(true);
			l.addFreshEntity(inek);
			l.addFreshEntity(balik);
			boolean disHedef = KitleKontrol.dusmanMi(oyuncu(sv), inek);
			inek.teleportTo(IC.getX() + 1, IC.getY(), IC.getZ() + 1);
			balik.teleportTo(IC.getX() + 3, IC.getY(), IC.getZ() + 1);
			return disHedef ? List.of(inek, balik) : List.<Mob>of();
		});
		kontrol("mac: alanin disindaki yaratik eski hedef kuralinda", giren.size(), giren.size() == 2);
		if (giren.size() == 2) {
			int g = bekle(700, sv -> disarida(giren.get(0)) && !sag(giren.get(1)));
			kontrol("mac: sonradan giren inek tasinir, balik silinir (tick)", g, g >= 0);
		}
		c.runOnClient(mc -> mc.gui.setScreen(null));
		c.waitTicks(10);
		c.takeScreenshot(ekranOnEki + "macta");
	}

	private static String hedefler(ServerPlayer p, LivingEntity e) {
		return KitleKontrol.dusmanMi(p, e) + "/" + OtomatikSaldiri.hedefOlabilir(p, e) + "/" + Hedefleme.secilebilir(p, e);
	}

	private void ayriBoyut() {
		String sonuc = s.computeOnServer(sv -> {
			ServerLevel v = VadiBoyutu.seviye(sv);
			if (v == null) return "boyut yok";
			SkeletonHorse tuzak = yarat(v, EntityTypes.SKELETON_HORSE, 88, 30, 68);
			tuzak.setTrap(true);
			Mob modlu = yarat(v, YabanciTestModu.ZOMBI, 90, 30, 68);
			return v.addFreshEntity(tuzak) + " " + v.addFreshEntity(modlu);
		});
		kontrol("ayri Vadi boyutu: tuzak ve modlu yaratik dogmaz", sonuc, sonuc.equals("false false"));
	}
}
