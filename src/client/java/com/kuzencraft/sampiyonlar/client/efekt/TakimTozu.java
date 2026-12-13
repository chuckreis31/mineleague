package com.kuzencraft.sampiyonlar.client.efekt;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.client.TakimRengi;
import com.kuzencraft.sampiyonlar.network.TozPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Toplu takım tozu ({@link TozPayload}, sunucuda {@code champion.TozTamponu}): her noktayı vanilla parçacık paketinin
 * istemcideki işlenişiyle aynı biçimde (adet 0 = tek parçacık; yoksa Gauss saçılmalı {@code adet} parçacık, hızsız) üretir.
 * Renk {@link TakimRengi} kuralıyla: noktanın takımı bana dostsa dost rengi (mavi), değilse rakip rengi. Durum tutmaz.
 * <p>
 * Ar-Ge 27 tur 4: kameranın dibinde doğan toz (yakın kadroda ekran ortasını kaplıyordu) seyrelir ve küçülür, çok yakında
 * hiç doğmaz; uzaktaki toz aynı kalır ({@code gorunum.json → efektOkunurlugu → mcToz*}). Toz parçacığı opak katmanda
 * çizildiği için soldurma yok: boy ve sıklık kısılır. Mesafe doğarken ölçülür (toz 0,4–2 sn yaşar).
 */
public final class TakimTozu {
	private TakimTozu() {}

	private static final RandomSource RASTGELE = RandomSource.create();
	private static final JsonObject AYAR = com.kuzencraft.sampiyonlar.stat.BirimGorunumu.ayar().getAsJsonObject("efektOkunurlugu");
	static final float GIZLE = AYAR.get("mcTozGizle").getAsFloat(), TAM = AYAR.get("mcTozTam").getAsFloat();
	static final float EN_KUCUK = AYAR.get("mcTozEnKucuk").getAsFloat(), EN_AZ_SIKLIK = AYAR.get("mcTozEnAzSiklik").getAsFloat();
	/** Yakın tozun boyu bu kadar basamağa yuvarlanır (paket başına en çok stil × BASAMAK parçacık seçeneği). */
	private static final int BASAMAK = 4;

	/** Testler için: şimdiye dek alınan nokta sayısı. */
	public static volatile int alinanNokta;
	/** Testler/ölçüm: kameraya yakınlık yüzünden doğmayan parçacık sayısı. */
	public static volatile int yakinAtlanan;

	/**
	 * Kameraya {@code d} blok uzaklıktaki toz için 0..1 yakınlık eğrisi: 0 = çizilmez (GIZLE içinde), 1 = aynen (TAM'dan
	 * uzak), arası yumuşak (smoothstep).
	 */
	static float uzaklikCarpani(double d) {
		if (d >= TAM) return 1F;
		if (d <= GIZLE) return 0F;
		float t = (float) ((d - GIZLE) / (TAM - GIZLE));
		return t * t * (3 - 2 * t);
	}

	public static void al(TozPayload p) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null) return;
		alinanNokta += p.noktalar().size();
		Vec3 kamera = mc.gameRenderer.mainCamera().position();
		int n = p.stiller().size();
		DustParticleOptions[] tozlar = new DustParticleOptions[n];
		int[] renkler = new int[n];
		// [stil * BASAMAK + basamak]: yakın tozun küçültülmüş seçenekleri, ilk gerektiğinde kurulur
		DustParticleOptions[] kucukler = null;
		for (int i = 0; i < n; i++) {
			TozPayload.Stil s = p.stiller().get(i);
			renkler[i] = TakimRengi.renk(s.mavi(), s.dostRenk(), s.rakipRenk());
			tozlar[i] = new DustParticleOptions(renkler[i], s.boyut());
		}
		for (TozPayload.Nokta nk : p.noktalar()) {
			TozPayload.Stil s = p.stiller().get(nk.stil());
			double x = p.ox() + nk.x() / TozPayload.KAYMA, y = p.oy() + nk.y() / TozPayload.KAYMA, z = p.oz() + nk.z() / TozPayload.KAYMA;
			int adet = Math.max(1, s.adet());
			for (int i = 0; i < adet; i++) {
				double px = x, py = y, pz = z;
				if (s.adet() > 0) {
					px += RASTGELE.nextGaussian() * s.dx();
					py += RASTGELE.nextGaussian() * s.dy();
					pz += RASTGELE.nextGaussian() * s.dz();
				}
				DustParticleOptions toz = tozlar[nk.stil()];
				double dx = px - kamera.x, dy = py - kamera.y, dz = pz - kamera.z;
				double d2 = dx * dx + dy * dy + dz * dz;
				if (d2 < TAM * TAM) {
					float k = uzaklikCarpani(Math.sqrt(d2));
					// sıklık: yakında yalnız bir kısmı doğar
					if (k <= 0 || RASTGELE.nextFloat() > EN_AZ_SIKLIK + (1 - EN_AZ_SIKLIK) * k) {
						yakinAtlanan++;
						continue;
					}
					int b = Math.min(BASAMAK - 1, (int) (k * BASAMAK));
					if (kucukler == null) kucukler = new DustParticleOptions[n * BASAMAK];
					int j = nk.stil() * BASAMAK + b;
					if (kucukler[j] == null) {
						float boy = EN_KUCUK + (1 - EN_KUCUK) * (b + 0.5F) / BASAMAK;
						kucukler[j] = new DustParticleOptions(renkler[nk.stil()], s.boyut() * boy);
					}
					toz = kucukler[j];
				}
				level.addParticle(toz, false, false, px, py, pz, 0, 0, 0);
			}
		}
	}
}
