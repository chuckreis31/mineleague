package com.kuzencraft.sampiyonlar.client.efekt;

import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.katki;
import static com.kuzencraft.sampiyonlar.client.efekt.Ciz.renk;

import com.kuzencraft.sampiyonlar.champion.Nisan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Yetenek tuşu basılı tutulurken yere çizilen menzil göstergesi (LoL'deki nişan göstergeleri gibi).
 * Sadece yerel oyuncu görür. Hesaplamalar sunucudaki nişan alma ile aynıdır, böylece gösterge doğruyu söyler.
 */
public final class Gosterge {
	private static final int RENK = 0x9FD8FF;
	private static final int HEDEF_RENK = 0xFF6A5A;

	/** Şu an nişan alınan yetenek (null = yok). {@code SampiyonlarClient} ayarlar. */
	public static Nisan aktif;
	/** WASD yönü (dünya koordinatında, yatay; sıfırsa bakış yönü). */
	public static Vec3 hareketYonu = Vec3.ZERO;
	/** Duvar aşan atılmanın önizlenen inişi ({@code DuvarOnizleme}; null = önizleme yok, çizgi menzil sonunda biter). */
	public static Vec3 duvarVaris;

	private Gosterge() {}

	static void ciz(Ciz c) {
		Nisan n = aktif;
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (n == null || p == null || n.tur() == Nisan.Tur.YOK) return;
		Vec3 ayak = p.getPosition(c.kesir).add(0, 0.06, 0);
		Vec3 bakis = p.getViewVector(c.kesir);
		Vec3 duz = new Vec3(bakis.x, 0, bakis.z);
		duz = duz.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : duz.normalize();
		float nabiz = 0.8F + 0.2F * Mth.sin(c.zaman * 0.4F);
		float menzil = (float) n.menzil(), gen = (float) n.genislik();

		switch (n.tur()) {
			case CIZGI -> {
				Vec3 son = ayak.add(duz.scale(menzil));
				c.zeminSerit(katki("serit"), ayak.add(duz.scale(0.6)), son, gen, renk(RENK, 0.7F * nabiz, true), 0, 1);
				c.yatay(katki("halka_ince"), son, gen * 0.6F, 0, renk(RENK, 0.5F, true));
			}
			case ALAN -> {
				c.yatay(katki("halka_ince"), ayak, menzil, 0, renk(RENK, 0.3F, true));
				Vec3 dv = duvarVaris;
				if (dv != null && n.duvarAsar()) {
					// Duvarın ardındaki iniş (Roket Zıplayışı; DuvarOnizleme): altın rengi alan
					Vec3 h = dv.add(0, 0.06, 0);
					c.yatay(katki("halka_kalin"), h, gen, c.zaman * 0.02F, renk(0xFFD36A, 0.7F * nabiz, true));
					c.yatay(katki("daire"), h.add(0, -0.01, 0), gen, 0, renk(0xFFD36A, 0.18F, true));
					return;
				}
				Vec3 hedef = yereNisan(p, c.kesir, menzil);
				if (hedef != null) {
					Vec3 h = hedef.add(0, 0.06, 0);
					c.yatay(katki("halka_kalin"), h, gen, c.zaman * 0.02F, renk(RENK, 0.55F * nabiz, true));
					c.yatay(katki("daire"), h.add(0, -0.01, 0), gen, 0, renk(RENK, 0.12F, true));
				}
			}
			case HEDEF -> {
				c.yatay(katki("halka_ince"), ayak, menzil, 0, renk(RENK, 0.3F, true));
				LivingEntity h = nisanAlinan(p, c.kesir, menzil, false);
				if (h != null) {
					float r = Math.max(0.7F, h.getBbWidth() * 1.2F);
					c.yatay(katki("halka_kalin"), h.getPosition(c.kesir).add(0, 0.06, 0), r, c.zaman * 0.05F, renk(HEDEF_RENK, 0.8F * nabiz, true));
				}
			}
			case DOST -> {
				c.yatay(katki("halka_ince"), ayak, menzil, 0, renk(0x8AFFA0, 0.3F, true));
				LivingEntity d = nisanAlinan(p, c.kesir, menzil, true);
				if (d != null) {
					float r = Math.max(0.7F, d.getBbWidth() * 1.2F);
					c.yatay(katki("halka_kalin"), d.getPosition(c.kesir).add(0, 0.06, 0), r, c.zaman * 0.05F, renk(0x6AFF8A, 0.8F * nabiz, true));
				}
			}
			case YON -> {
				Vec3 yon = hareketYonu.lengthSqr() > 1.0E-4 ? hareketYonu : duz;
				Vec3 dv = duvarVaris;
				if (dv != null && n.duvarAsar()) {
					// Duvarın ardındaki iniş: altın rengi şerit + dönen halka
					Vec3 son = dv.add(0, 0.06, 0);
					c.zeminSerit(katki("serit"), ayak.add(yon.scale(0.5)), son, 1.2F, renk(0xFFD36A, 0.8F * nabiz, true), 0, 1);
					c.yatay(katki("halka_kalin"), son, 0.9F, c.zaman * 0.05F, renk(0xFFD36A, 0.9F * nabiz, true));
					c.yatay(katki("daire"), son.add(0, -0.01, 0), 0.9F, 0, renk(0xFFD36A, 0.25F, true));
					return;
				}
				Vec3 son = ayak.add(yon.scale(menzil));
				c.zeminSerit(katki("serit"), ayak.add(yon.scale(0.5)), son, 1.2F, renk(RENK, 0.75F * nabiz, true), 0, 1);
				c.yatay(katki("halka_kalin"), son, 0.7F, 0, renk(RENK, 0.6F, true));
			}
			case CEVRE -> c.yatay(katki("halka_kalin"), ayak, gen, c.zaman * 0.02F, renk(RENK, 0.4F * nabiz, true));
			case DUVAR -> {
				Vec3 merkez = ayak.add(duz.scale(menzil));
				Vec3 yan = new Vec3(-duz.z, 0, duz.x).scale(gen / 2);
				c.zeminSerit(katki("serit"), merkez.subtract(yan), merkez.add(yan), 0.9F, renk(RENK, 0.75F * nabiz, true), 0, 1);
			}
			default -> {}
		}
	}

	/** Sunucudaki {@code Hedefleme.yereNisan} ile aynı: bakılan zemin noktası (havaya bakılırsa aşağı iner). */
	private static Vec3 yereNisan(LocalPlayer p, float kesir, double menzil) {
		Level level = p.level();
		Vec3 goz = p.getEyePosition(kesir);
		Vec3 bitis = goz.add(p.getViewVector(kesir).scale(menzil));
		BlockHitResult sonuc = level.clip(new ClipContext(goz, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		Vec3 nokta = sonuc.getType() == HitResult.Type.MISS ? bitis : sonuc.getLocation();
		BlockPos bp = BlockPos.containing(nokta.x, nokta.y + 0.01, nokta.z);
		for (int i = 0; i < 14; i++) {
			BlockPos alt = bp.below();
			if (!level.getBlockState(alt).getCollisionShape(level, alt).isEmpty()) {
				return new Vec3(nokta.x, bp.getY(), nokta.z);
			}
			bp = alt;
		}
		return null;
	}

	/** Sunucudaki {@code Hedefleme.nisanAlinan / nisanAlinanDost} ile aynı mantık. @param dost true: sadece takım arkadaşları */
	private static LivingEntity nisanAlinan(LocalPlayer p, float kesir, double menzil, boolean dost) {
		Vec3 goz = p.getEyePosition(kesir);
		Vec3 bitis = goz.add(p.getViewVector(kesir).scale(menzil));
		HitResult blok = p.level().clip(new ClipContext(goz, bitis, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (blok.getType() != HitResult.Type.MISS) bitis = blok.getLocation();
		AABB alan = p.getBoundingBox().expandTowards(bitis.subtract(goz)).inflate(1.0);
		EntityHitResult sonuc = ProjectileUtil.getEntityHitResult(p, goz, bitis, alan,
				e -> e instanceof LivingEntity le && le.isAlive() && !le.isSpectator() && p.isAlliedTo(le) == dost && e.isPickable(), menzil * menzil);
		if (sonuc == null) return null;
		Entity e = sonuc.getEntity();
		return e instanceof LivingEntity le ? le : null;
	}
}
