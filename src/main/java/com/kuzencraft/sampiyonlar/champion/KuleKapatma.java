package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Kule;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.mac.Yapilar;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Kuleleri süreli devre dışı bırakma (LoL Volibear'ın Fırtına Getiren'i: "alandaki kuleler 2-4 sn çalışmaz"). Devre dışı
 * kule hedef tutmaz ve ateş etmez ({@link Kule#devreDisiBirak}); üstünde kararmış fırtına görseli. Yalnız düşman kuleleri;
 * Nexus ve inhibitörler kule değildir. Yeni bir kule susturan yetenek {@link #alanda} çağırsın.
 */
public final class KuleKapatma {
	private KuleKapatma() {}

	/**
	 * {@code nokta} çevresindeki ({@code yaricap} blok, kulenin kenarına göre yatay) düşman kulelerini {@code tick} süre
	 * devre dışı bırakır.
	 * @return devre dışı kalan kuleler (ör. aynı hasarı onlara da vermek için {@link #hasarVer})
	 */
	public static List<Kule> alanda(ServerPlayer kaynak, Vec3 nokta, double yaricap, int tick) {
		List<Kule> l = new ArrayList<>();
		String takim = Takimlar.takimi(kaynak);
		ServerLevel level = kaynak.level();
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || !k.isAlive() || k.level() != level) continue;
			if (takim != null && takim.equals(k.takim())) continue;
			double dx = k.getX() - nokta.x, dz = k.getZ() - nokta.z;
			if (Math.sqrt(dx * dx + dz * dz) - k.getBbWidth() / 2 > yaricap) continue;
			k.devreDisiBirak(tick);
			GorselEfekt.varlik(level, GorselEfekt.STIL_KULE_KAPALI, k, 1, tick);
			level.playSound(null, k.getX(), k.getY() + k.getBbHeight(), k.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 1.5F, 0.6F);
			l.add(k);
		}
		return l;
	}

	/** Yapıya yetenek hasarı (normalde yetenekler yapılara işlemez; korunan yapı yine hasar almaz). */
	public static float hasarVer(ServerPlayer kaynak, VadiYapisi y, double miktar, Hasar.Tur tur) {
		return VadiYapisi.yetenekHasari(kaynak, y, miktar, tur);
	}
}
