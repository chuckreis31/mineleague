package com.kuzencraft.sampiyonlar.mac;

import net.minecraft.core.particles.ParticleTypes;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Nehir yengeci (LoL Rift Scuttler). Saldırmaz; nehrin kendi yarısında halka biçimli bir yolda yavaşça (155) dolaşır.
 * Bir şampiyon vurunca tam hızla (255) ondan uzağa kaçar, yine nehir yolunda kalarak. Ölünce {@link Yengecler} öldürene
 * altın/TP verir ve hız türbesini kurar. Can çubuğu ve vurulabilirlik orman canavarlarıyla aynı (bu yüzden alt sınıf).
 * Değerler {@code lol_degerleri.json → orman.yengec}.
 */
public class NehirYengeci extends OrmanCanavari {
	private List<Vec3> yol = List.of();
	private int hedefNokta, yolTazele, kacmaBitis;
	/** Son {@code moveTo}'nun yol kuramadığı nokta: ona her tick değil {@link Minyon#YOL_YOK_BEKLE} tick'te bir yol ara (Minyon'daki gibi). */
	private Vec3 kurulamayan;
	private int yon = 1;
	private ServerPlayer kacilan;
	private double zirhY, buyuDirenciY;
	private int seviyeY = 1;
	private boolean kaciyor;
	/** Boşluk yengeci (20:00 sonrası, kalıcı). */
	private boolean bosluk;
	Yengecler.Nehir nehir;

	public NehirYengeci(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
	}

	static JsonObject veri() {
		return LolVeri.orman().getAsJsonObject("yengec");
	}

	void kur(Yengecler.Nehir nehir, int baslangic, int seviye, boolean ilk) {
		this.nehir = nehir;
		this.yol = nehir.yol;
		this.hedefNokta = baslangic;
		this.seviyeY = seviye;
		JsonObject t = veri();
		double can = seviyeli(t, "can", seviye);
		if (ilk) can *= 1 - t.get("ilkCanAzaltma").getAsDouble();
		zirhY = t.get("zirh").getAsDouble();
		buyuDirenciY = t.get("buyuDirenci").getAsDouble();
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(can);
		setHealth((float) can);
		double boy = t.get("boy").getAsDouble();
		if (ilk) boy *= 1 - t.get("ilkBoyAzaltma").getAsDouble();
		getAttribute(Attributes.SCALE).setBaseValue(boy);
		hiz(false);
	}

	public boolean bosluk() {
		return bosluk;
	}

	/** Baron doğdu: kalıcı Boşluk yengeci (wiki: can artmaz, ilk doğuştaki küçüklük kalkar). */
	void boslukYap() {
		bosluk = true;
		getAttribute(Attributes.SCALE).setBaseValue(veri().get("boy").getAsDouble());
	}

	private void hiz(boolean kac) {
		kaciyor = kac;
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(Minyonlar.hizOzniteligi(veri().get(kac ? "kacmaHizi" : "yuruyusHizi").getAsDouble()));
	}

	@Override
	public int seviye() {
		return seviyeY;
	}

	@Override
	public double zirh() {
		return zirhY;
	}

	@Override
	public double buyuDirenci() {
		return buyuDirenciY;
	}

	public boolean kaciyor() {
		return kaciyor;
	}

	public ServerPlayer kacilan() {
		return kacilan;
	}

	// --- Yapay zekâ -----------------------------------------------------------------------------------------

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level); // kampı yok: üst sınıf hiçbir şey yapmaz
		if (bosluk && tickCount % 8 == 0) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 0.6, getZ(), 3, 0.4, 0.3, 0.4, 0.01);
		}
		if (yol.isEmpty()) return;
		boolean kac = kacilan != null && kacilan.isAlive() && tickCount < kacmaBitis;
		if (kac != kaciyor) {
			hiz(kac);
			yolTazele = 0;
			if (!kac) kacilan = null;
		}
		Vec3 h = yol.get(hedefNokta);
		double uzak = Math.sqrt(Math.pow(getX() - h.x, 2) + Math.pow(getZ() - h.z, 2));
		if (uzak < 1.5) {
			hedefNokta = kac ? kacmayaDevam() : Math.floorMod(hedefNokta + yon, yol.size());
			yolTazele = 0;
			h = yol.get(hedefNokta);
		}
		if (yolTazele-- <= 0 || getNavigation().isDone() && kurulamayan != h) {
			boolean kuruldu = getNavigation().moveTo(h.x, h.y, h.z, 1.0);
			kurulamayan = kuruldu ? null : h;
			yolTazele = kuruldu ? (kac ? 6 : 20) : Minyon.YOL_YOK_BEKLE;
		}
	}

	/** Halkada iki yöne bakar: saldırgandan daha uzak olan komşu noktaya kaçar (nehirden çıkmaz). */
	private int kacisNoktasi() {
		int n = yol.size();
		int ileri = Math.floorMod(hedefNokta + 1, n), geri = Math.floorMod(hedefNokta - 1, n);
		Vec3 s = kacilan.position();
		boolean ileriIyi = yol.get(ileri).distanceToSqr(s) >= yol.get(geri).distanceToSqr(s);
		yon = ileriIyi ? 1 : -1;
		return ileriIyi ? ileri : geri;
	}

	/**
	 * Kaçarken halkada aynı yönde koşmayı sürdürür (her noktada yeniden seçmek halkanın ucunda gidip gelmeye yol
	 * açıyordu); sıradaki nokta saldırganın dibindeyse yön değiştirir.
	 */
	private int kacmayaDevam() {
		int n = yol.size();
		int ileri = Math.floorMod(hedefNokta + yon, n);
		double yakin = veri().get("kacmaYakin").getAsDouble();
		if (yol.get(ileri).distanceToSqr(kacilan.position()) < yakin * yakin) {
			yon = -yon;
			ileri = Math.floorMod(hedefNokta + yon, n);
		}
		return ileri;
	}

	/** Şampiyon vurdu: tam hızla ondan kaç (LoL: şampiyon hasarı kaçılan kişiyi değiştirir). */
	void kac(ServerPlayer p) {
		boolean yeni = kacilan != p || !kaciyor;
		kacilan = p;
		kacmaBitis = tickCount + (int) Math.round(veri().get("kacmaSuresi").getAsDouble() * 20);
		if (yeni) {
			hedefNokta = kacisNoktasi();
			hiz(true);
			yolTazele = 0;
		}
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource kaynak, float hasar) {
		boolean sonuc = super.hurtServer(level, kaynak, hasar);
		if (sonuc && isAlive() && kaynak.getEntity() instanceof ServerPlayer p) kac(p);
		return sonuc;
	}

	@Override
	public void die(DamageSource kaynak) {
		boolean ilk = !isRemoved() && !dead;
		super.die(kaynak); // kampı yok: Orman.oldu bir şey yapmaz
		if (ilk && level() instanceof ServerLevel) Yengecler.oldu(this, kaynak);
	}
}
