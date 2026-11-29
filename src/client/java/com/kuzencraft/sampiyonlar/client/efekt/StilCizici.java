package com.kuzencraft.sampiyonlar.client.efekt;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * Bir stil aralığının çizicisi: efekt türü başına bir yöntem. Şampiyonun çizicisi {@code client/efekt/stil/} altında
 * bu sınıftan türer, {@link StilSahibi} ile şampiyonunu bildirir ve çizdiği türlerin yöntemini ezer:
 *
 * <pre>{@code
 * @StilSahibi(OrnekSampiyon.class)
 * public final class OrnekSampiyonEfektleri extends StilCizici {
 *     @Override
 *     public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
 *         Vec3 p = ef.p;
 *         float boyut = ef.boyut;
 *         switch (ef.stil) {
 *             case STIL_OS_ISABET -> c.kure(katki("yildiz"), p, boyut * buyu, t * 0.3F, renk(0xFFD050, sonme, true));
 *             default -> super.patlama(c, ef, o, t, buyu, sonme);
 *         }
 *     }
 * }
 * }</pre>
 *
 * Başka dosyaya kayıt gerekmez ({@link Stiller} paketi tarar). Buradaki gövdeler efektin {@code ortak(...)} yöntemine
 * düşer: şampiyona ait olmayan stiller ve türün varsayılan görünümü ({@link Efektler}). Ortak parametreler:
 * {@code ef} efektin kendisi (konum, boyut, yaş gibi alanları), {@code t} yaş (tick + kare kesri), {@code o} 0..1 ilerleme.
 */
public class StilCizici {
	/** @param p merminin bu karedeki konumu @param gorunur 1 → durunca 0'a söner; iz için {@code ef.izCiz(...)} */
	public void mermi(Ciz c, Efektler.Mermi ef, Vec3 p, float t, float gorunur) {
		ef.ortak(c, p, t, gorunur);
	}

	/** @param buyu 0.5 → 1.2 büyüme çarpanı @param sonme 1 → 0 sönme */
	public void patlama(Ciz c, Efektler.Patlama ef, float o, float t, float buyu, float sonme) {
		ef.ortak(c, o, t, buyu, sonme);
	}

	public void yer(Ciz c, Efektler.Yer ef, float o, float t) {
		ef.ortak(c, o, t);
	}

	/** Oluşum gecikmesi olan halka kafes (gecikme ve evreler {@code ef}'te). */
	public void kafes(Ciz c, Efektler.Kafes ef, float t) {
		ef.ortak(c, t);
	}

	/** @param uzunluk {@code ef.a} → {@code ef.b} uzaklığı */
	public void isin(Ciz c, Efektler.Isin ef, float o, float t, float uzunluk) {
		ef.ortak(c, o, t, uzunluk);
	}

	/** @param s 1 → 0 sönme */
	public void sutun(Ciz c, Efektler.Sutun ef, float o, float t, float s) {
		ef.ortak(c, o, t, s);
	}

	/** @param e takip edilen varlık @param taban ayak konumu (kare kesriyle) @param h boyu @param s yumuşak aç-kapa (0..1) */
	public void varlik(Ciz c, Efektler.VarlikEfekti ef, Entity e, Vec3 taban, float h, float o, float t, float s) {
		ef.ortak(c, e, taban, h, o, t, s);
	}

	/** @param p düşen cismin bu karedeki konumu (iniş noktası {@code ef.yer}) */
	public void dusen(Ciz c, Efektler.Dusen ef, Vec3 p, float o, float t) {
		ef.ortak(c, p, o, t);
	}

	/** @param a,b iki varlığın bağ noktaları @param s yumuşak aç-kapa (0..1) @param uz a → b uzaklığı */
	public void bag(Ciz c, Efektler.Bag ef, Vec3 a, Vec3 b, float o, float t, float s, float uz) {
		ef.ortak(c, a, b, o, t, s, uz);
	}
}
