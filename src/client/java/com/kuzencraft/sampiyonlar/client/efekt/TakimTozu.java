package com.kuzencraft.sampiyonlar.client.efekt;

import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.network.TozPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;

/**
 * Toplu takım tozu ({@link TozPayload}, sunucuda {@code champion.TozTamponu}): her noktayı vanilla parçacık paketinin
 * istemcideki işlenişiyle aynı biçimde (adet 0 = tek parçacık; yoksa Gauss saçılmalı {@code adet} parçacık, hızsız) üretir.
 * Renk {@link TakimRengi} kuralıyla: noktanın takımı bana dostsa dost rengi (mavi), değilse rakip rengi. Durum tutmaz.
 */
public final class TakimTozu {
	private TakimTozu() {}

	private static final RandomSource RASTGELE = RandomSource.create();

	/** Testler için: şimdiye dek alınan nokta sayısı. */
	public static volatile int alinanNokta;

	public static void al(TozPayload p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		alinanNokta += p.noktalar().size();
		DustParticleOptions[] tozlar = new DustParticleOptions[p.stiller().size()];
		for (int i = 0; i < tozlar.length; i++) {
			TozPayload.Stil s = p.stiller().get(i);
			tozlar[i] = new DustParticleOptions(TakimRengi.renk(s.mavi(), s.dostRenk(), s.rakipRenk()), s.boyut());
		}
		for (TozPayload.Nokta n : p.noktalar()) {
			TozPayload.Stil s = p.stiller().get(n.stil());
			double x = p.ox() + n.x() / TozPayload.KAYMA, y = p.oy() + n.y() / TozPayload.KAYMA, z = p.oz() + n.z() / TozPayload.KAYMA;
			if (s.adet() == 0) {
				level.addParticle(tozlar[n.stil()], false, false, x, y, z, 0, 0, 0);
				continue;
			}
			for (int i = 0; i < s.adet(); i++) {
				level.addParticle(tozlar[n.stil()], false, false, x + RASTGELE.nextGaussian() * s.dx(), y + RASTGELE.nextGaussian() * s.dy(),
						z + RASTGELE.nextGaussian() * s.dz(), 0, 0, 0);
			}
		}
	}
}
