package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Şampiyona özel bot kuralının ({@link BotKurali}) botun iç durumuna açık yüzü: yetenek kullanma, bakma, algı sorguları.
 * Karar aralığında çağrılan {@link BotKurali#karar} sırasında {@link #rakipler} / {@link #isinlanmaHedefi} o kararın algısını
 * okur; başka zamanlarda boş döner.
 */
public final class BotBaglami {
	private final BotZeka z;
	/** O anki kararın algısı ({@link BotOzel#karar}); karar dışında null. */
	BotAlgi algi;

	BotBaglami(BotZeka z) {
		this.z = z;
	}

	public ServerPlayer bot() {
		return z.bot;
	}

	public PlayerState ps() {
		return AbilityManager.durum(z.bot);
	}

	public Statlar st() {
		PlayerState ps = ps();
		return ps == null ? null : ps.statlar;
	}

	/** Bot karar sayacı (tick). */
	public int sayac() {
		return z.sayac;
	}

	/** Zorluğa göre ayar ({@code botlar.json → zorluk}). */
	public double ayar(String ad) {
		return z.ayar(ad);
	}

	/** Şampiyona özel ayar ({@code botlar.json → ozel}). */
	public static double ozelAyar(String ad) {
		return Botlar.veri().getAsJsonObject("ozel").get(ad).getAsDouble();
	}

	/** Can oranı (0-1). */
	public double oran() {
		return z.bot.getHealth() / Math.max(1, z.bot.getMaxHealth());
	}

	public boolean geriCekiliyor() {
		return z.geriCekil;
	}

	/** Bu hedefi öldürmeye girişmiş (öldürme takası) mi? */
	public boolean oldurmeyeCalisiyor(LivingEntity hedef) {
		return z.savas.takasOldur && z.savas.takasHedefi == hedef;
	}

	/** Yuva öğrenilmiş, beklemesi bitmiş ve bedeli ödenebilir mi? */
	public boolean hazir(int slot) {
		PlayerState ps = ps();
		Statlar st = st();
		if (ps == null || st == null || !ps.ogrenildi(slot) || ps.sayaclar[slot] > 0 || ps.sampiyon.temelBekleme(slot) == 0) return false;
		return !st.veri.kaynak.bedelli() || st.mana >= StatMotoru.manaBedeli(ps, slot);
	}

	/** Yuvaya basar ({@code yon}: yatay yön, null/sıfır = bakılan yön). @return yetenek çalıştı (bekleme başladı) */
	public boolean kullan(int slot, Vec3 yon) {
		PlayerState ps = ps();
		return ps != null && z.yetenek.kullan(ps, slot, yon == null ? Vec3.ZERO : yon);
	}

	/** Aynı yuvaya <b>tekrar basar</b> (kanal içinde ikinci basış, harita seçimi sonrası ikinci basış gibi bekleme sayacı değişmeyen kullanım). */
	public void tekrarBas(int slot) {
		AbilityManager.useAbility(z.bot, new YetenekKullanPayload(slot, 0, 0));
	}

	public void bak(LivingEntity e, boolean ayak) {
		z.bak(e, ayak);
	}

	/** Saldırı menzilim (blok, gözden hedefin kutusuna). */
	public double menzil() {
		return z.menzil(st());
	}

	/** {@code e}ye bakıp normal vuruş dener (kaçarken karşılık vermek gibi; menzil dışıysa vurmaz). */
	public void saldir(LivingEntity e) {
		z.bak(e, false);
		com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri.dene(z.bot, e);
	}

	/** Yatayda {@code nokta}ya doğru, bakışı oradaki zemine indirerek bakar (yere nişanlı yetenek için). */
	public void yereBak(Vec3 nokta) {
		Vec3 g = z.bot.getEyePosition();
		double dx = nokta.x - g.x, dz = nokta.z - g.z;
		float yaw = BotZeka.aciYaw(new Vec3(dx, 0, dz));
		float pitch = (float) Math.toDegrees(Math.atan2(g.y - nokta.y, Math.sqrt(dx * dx + dz * dz)));
		bakisAyarla(yaw, pitch);
	}

	/** Bu yöne (yatay) bakar. */
	public void yoneBak(Vec3 yon) {
		bakisAyarla(BotZeka.aciYaw(yon), 0);
	}

	private void bakisAyarla(float yaw, float pitch) {
		z.bot.setYRot(yaw);
		z.bot.setYHeadRot(yaw);
		z.bot.setYBodyRot(yaw);
		z.bot.setXRot(pitch);
	}

	/** Hareketi bırakır (bu tick girdi yok). */
	public void dur() {
		z.dur();
	}

	public double kenarMesafe(LivingEntity e) {
		return z.kenarMesafe(e);
	}

	/** Takımımın gördüğü (sis gizlemiyor) birim mi? */
	public boolean gorunur(LivingEntity e) {
		return BotAlgi.gorunur(Takimlar.takimi(z.bot), e);
	}

	/** Rakip şampiyon (oyuncu, bot, kukla) mu, canlı ve görünür mü? */
	public boolean gorunenRakipSampiyon(LivingEntity e) {
		if (e == z.bot || !e.isAlive() || !(e instanceof ServerPlayer || e instanceof Kukla) || !KitleKontrol.dusmanMi(z.bot, e)) return false;
		if (e instanceof ServerPlayer p && (p.isSpectator() || Mac.oluMu(p))) return false;
		return gorunur(e);
	}

	/** {@code merkez}in {@code r} blok çevresindeki görünen rakip şampiyonlar (kuklalar dahil). */
	public List<LivingEntity> rakipSampiyonlar(Vec3 merkez, double r) {
		List<LivingEntity> l = new ArrayList<>();
		for (LivingEntity e : z.bot.level().getEntitiesOfClass(LivingEntity.class, new AABB(merkez, merkez).inflate(r))) {
			if (gorunenRakipSampiyon(e) && BotAlgi.yatay(e.position(), merkez) <= r) l.add(e);
		}
		return l;
	}

	/** Bu kararın algısındaki görünen rakip şampiyonlar (24 blok; karar dışında boş). */
	public List<ServerPlayer> rakipler() {
		return algi == null ? List.of() : algi.rakipler;
	}

	/** Canlı dost şampiyonlar (ben hariç; botlar dahil). */
	public List<ServerPlayer> dostlar() {
		List<ServerPlayer> l = new ArrayList<>();
		String takim = Takimlar.takimi(z.bot);
		for (ServerPlayer p : z.bot.level().players()) {
			if (p != z.bot && p.isAlive() && !p.isSpectator() && !Mac.oluMu(p) && takim != null && takim.equals(Takimlar.takimi(p))) l.add(p);
		}
		return l;
	}

	/** Takım görevi rolümün koridorundan farklı bir koridorda dalga itmek mi (karar dışında false)? */
	public boolean yanKoridorItmesi() {
		return algi != null && algi.gorev.tur() == BotTakim.GorevTuru.IT && algi.gorev.koridor() != null
				&& !algi.gorev.koridor().equals(z.hareket.rolKoridoru());
	}

	/** Üstteki Işınlanma büyüsüyle aynı varış seçimi: görev koridorunun en öndeki güvenli dost kulesi / minyonu (yoksa ya da yakınsa null). */
	public LivingEntity isinlanmaHedefi() {
		return algi == null ? null : z.yetenek.isinlanmaHedefi(algi, true);
	}

	public Champion sampiyon() {
		PlayerState ps = ps();
		return ps == null ? null : ps.sampiyon;
	}
}
