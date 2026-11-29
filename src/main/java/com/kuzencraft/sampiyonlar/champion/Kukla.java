package com.kuzencraft.sampiyonlar.champion;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Antrenman kuklası (LoL Antrenman Aracı'ndaki hedef kukla): yürümez, saldırmaz; yetenek ve efekt denemek için.
 * <ul>
 *   <li><b>Düşman kukla</b> (rakip takımda): vurulmayınca birkaç saniye sonra canı dolar; ölünce aynı yerde yeniden çıkar.</li>
 *   <li><b>Dost kukla</b> (senin takımında): yarım canla durur; iyileştirme ve kalkanlar ona gider, sonra yarıya döner.</li>
 * </ul>
 * LoL ölçeğinde can / zırh / büyü direnci taşır ({@code lol_degerleri.json → kukla}) ve şampiyon sayılır
 * ({@link Katilim#sampiyonMu}): öldürme / asist / infaz etkileri de denenebilir. Adının altında canı yazar.
 */
public class Kukla extends PathfinderMob implements LolBirimi {
	/** Ölen kuklaların yeniden çıkacağı yerler. */
	private record Bekleyen(ServerLevel level, Vec3 konum, float yaw, String takim, boolean dost, int tick) {}

	private static final List<Bekleyen> BEKLEYEN = new ArrayList<>();
	private static int saat;

	private float oncekiCan = -1;
	private int sonDegisim;
	private boolean dost;

	public Kukla(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder ozellikler() {
		return PathfinderMob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 1000)
				.add(Attributes.MOVEMENT_SPEED, 0.25)
				// Vanilla geri tepmesi kuklayı itmesin (LoL kuklası yerinden oynamaz); yetenek itme/çekmeleri hızla çalışır
				.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			saat++;
			for (Iterator<Bekleyen> it = BEKLEYEN.iterator(); it.hasNext();) {
				Bekleyen b = it.next();
				if (saat < b.tick()) continue;
				it.remove();
				koy(b.level(), b.konum(), b.yaw(), b.takim(), b.dost());
			}
		});
	}

	private static JsonObject veri() {
		return LolVeri.kukla();
	}

	private static double sayi(String anahtar, double varsayilan) {
		JsonObject v = veri();
		return v.has(anahtar) ? v.get(anahtar).getAsDouble() : varsayilan;
	}

	/**
	 * Kukla koyar.
	 * @param takim scoreboard takımı (null = takımsız: herkese düşman)
	 * @param dost  dost kukla mı (yarım canla durur)
	 */
	public static Kukla koy(ServerLevel level, Vec3 konum, float yaw, String takim, boolean dost) {
		Kukla k = Sampiyonlar.KUKLA.create(level, EntitySpawnReason.COMMAND);
		if (k == null) return null;
		k.snapTo(konum.x, konum.y, konum.z, yaw, 0);
		k.setYHeadRot(yaw);
		k.setYBodyRot(yaw);
		k.dost = dost;
		var can = k.getAttribute(Attributes.MAX_HEALTH);
		if (can != null) can.setBaseValue(sayi("can", 1000));
		k.setHealth((float) (k.getMaxHealth() * (dost ? sayi("dostCanOrani", 0.5) : 1)));
		level.addFreshEntity(k);
		if (takim != null) level.getServer().getScoreboard().addPlayerToTeam(k.getScoreboardName(), Takimlar.takim(level.getServer().getScoreboard(), takim));
		k.adiYaz();
		return k;
	}

	/** Oyuncunun önüne (bakış yönünde {@code uzaklik} blok) dost ya da düşman kukla koyar. Takımsız oyuncu maviye girer. */
	public static Kukla oyuncuyaKoy(ServerPlayer p, boolean dost, double uzaklik) {
		String benim = Takimlar.takimi(p);
		if (benim == null) {
			Takimlar.katil(p, Takimlar.MAVI);
			benim = Takimlar.MAVI;
			p.sendSystemMessage(Component.translatable("sampiyonlar.kukla.mavi_takim"));
		}
		String takim = dost ? benim : Takimlar.MAVI.equals(benim) ? Takimlar.KIRMIZI : Takimlar.MAVI;
		Vec3 bakis = p.getLookAngle();
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		Vec3 yer = p.position().add(duz.scale(uzaklik));
		float yaw = (float) Math.toDegrees(Math.atan2(duz.x, -duz.z)); // oyuncuya dönük
		return koy(p.level(), yer, yaw, takim, dost);
	}

	/** Dünyadaki bütün kuklaları kaldırır. @return kaldırılan sayı */
	public static int temizle(MinecraftServer server) {
		BEKLEYEN.clear();
		int n = 0;
		for (ServerLevel l : server.getAllLevels()) {
			// Önce listeye al: gezerken discard etmek varlık haritasından silip bir sonrakini atlatabiliyor
			List<Kukla> liste = new ArrayList<>();
			for (var e : l.getAllEntities()) if (e instanceof Kukla k) liste.add(k);
			for (Kukla k : liste) {
				server.getScoreboard().removePlayerFromTeam(k.getScoreboardName());
				k.discard();
				n++;
			}
		}
		return n;
	}

	public boolean dost() {
		return dost;
	}

	@Override
	protected void registerGoals() {
		// Kukla hareket etmez ve saldırmaz
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		// Can değişince sayaç baştan; bir süre değişmezse düşman dolar, dost yarıya döner
		if (getHealth() != oncekiCan) {
			oncekiCan = getHealth();
			sonDegisim = tickCount;
			adiYaz();
		}
		if (tickCount - sonDegisim > sayi("yenilenme", 4) * 20) {
			float hedef = (float) (getMaxHealth() * (dost ? sayi("dostCanOrani", 0.5) : 1));
			if (Math.abs(getHealth() - hedef) > 0.5) setHealth(hedef);
		}
	}

	private void adiYaz() {
		setCustomName(Component.translatable(dost ? "sampiyonlar.kukla.dost" : "sampiyonlar.kukla.dusman", (int) Math.ceil(getHealth()), (int) getMaxHealth()));
		setCustomNameVisible(true);
	}

	@Override
	public double zirh() {
		return sayi("zirh", 0);
	}

	@Override
	public double buyuDirenci() {
		return sayi("buyuDirenci", 0);
	}

	/** Kukla çevreden (düşme, boğulma) hasar almaz; sadece saldırılar ve /kill. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		if (kaynak.getEntity() == null && !kaynak.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		return super.hurtServer(level, kaynak, hasar);
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak);
		// /kill ile kaldırılan değil, dövüşte ölen kukla aynı yerde yeniden çıkar
		if (ilk && level() instanceof ServerLevel l && kaynak.getEntity() != null) {
			BEKLEYEN.add(new Bekleyen(l, position(), getYRot(), getTeam() == null ? null : getTeam().getName(), dost,
					saat + (int) Math.round(sayi("yenidenDogma", 2) * 20)));
		}
		if (level() instanceof ServerLevel l && getTeam() != null) l.getServer().getScoreboard().removePlayerFromTeam(getScoreboardName());
	}

	@Override
	protected int getBaseExperienceReward(ServerLevel level) {
		return 0;
	}

	@Override
	public boolean removeWhenFarAway(double mesafe) {
		return false;
	}

	@Override
	public void checkDespawn() {}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource kaynak) {}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("Kukla", BEKLEYEN::clear); } // sıfırlama defteri
}
