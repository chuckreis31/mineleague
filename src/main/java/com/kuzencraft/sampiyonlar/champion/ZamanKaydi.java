package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Bir birimin son birkaç saniyelik konum ve can kaydı (LoL: Ekko'nun Kronokırılma'sı "4 sn önceki yerine döner, o sürede
 * kaybettiği canın bir kısmını geri alır"; ileride geri sarma / "X sn önceki yer" isteyen başka şampiyonlar da kullanır).
 * <p>Oyuncu başı şampiyon verisinde ({@code Champion.yeniVeri}) bir alan olarak tutulur ve şampiyonun {@code tick}'inde
 * {@link #kaydet} çağrılır; statik durum yoktur (sıfırlama defteri gerekmez). Boyut değişince eski kayıtlar geçersizdir
 * ({@link #once} başka boyuttaki kaydı döndürmez). Ölünce / bırakılınca {@link #sifirla}.
 * <p>Can LoL ölçeğinde tutulur ({@link Hasar#lolCan}); kayıp hesabı yalnız düşüşleri toplar (arada iyileşme kaybı silmez:
 * LoL "son 4 sn'de kaybedilen can").
 */
public final class ZamanKaydi {
	/** Tek tick'lik kayıt. {@code kayip}: bu kayda kadar (öncekinden) düşen LoL canı. */
	public record Kayit(long zaman, Vec3 konum, float bakisY, float bakisX, double can, double kayip, ResourceKey<Level> boyut) {}

	private final Kayit[] halka;
	private int bas; // sıradaki yazılacak yer
	private int sayi;

	/** @param tick en çok kaç tick geriye tutulur (geri sarma süresi + birkaç tick pay) */
	public ZamanKaydi(int tick) {
		halka = new Kayit[Math.max(2, tick + 1)];
	}

	/** Bu tick'in kaydı (aynı oyun zamanında ikinci çağrı yok sayılır). */
	public void kaydet(LivingEntity e) {
		long simdi = e.level().getGameTime();
		Kayit son = son();
		if (son != null && son.zaman() == simdi) return;
		if (son != null && son.zaman() > simdi) sifirla(); // dünya / sunucu zamanı geri gitti
		son = son();
		double can = Hasar.lolCan(e, e.getHealth());
		double kayip = son != null && son.boyut() == e.level().dimension() ? Math.max(0, son.can() - can) : 0;
		halka[bas] = new Kayit(simdi, e.position(), e.getYRot(), e.getXRot(), can, kayip, e.level().dimension());
		bas = (bas + 1) % halka.length;
		sayi = Math.min(halka.length, sayi + 1);
	}

	/** En son kayıt (yoksa null). */
	public Kayit son() {
		if (sayi == 0) return null;
		return halka[(bas - 1 + halka.length) % halka.length];
	}

	/**
	 * {@code tick} önceki kayıt: o ana en yakın, o andan yeni olmayan kayıt; o kadar eski kayıt yoksa elde olan en eskisi
	 * (şampiyon yeni seçildiyse). {@code e}'nin şimdiki boyutunda değilse null.
	 */
	public Kayit once(LivingEntity e, int tick) {
		if (sayi == 0) return null;
		long hedef = e.level().getGameTime() - tick;
		Kayit secilen = null;
		for (int i = 0; i < sayi; i++) {
			Kayit k = halka[(bas - 1 - i + 2 * halka.length) % halka.length];
			if (k.boyut() != e.level().dimension()) break; // boyut değişti: daha eskisi geçersiz
			secilen = k;
			if (k.zaman() <= hedef) break;
		}
		return secilen;
	}

	/** Son {@code tick} içinde kaybedilen toplam LoL canı (iyileşmeler düşülmez). */
	public double kayip(LivingEntity e, int tick) {
		long sinir = e.level().getGameTime() - tick;
		double toplam = 0;
		for (int i = 0; i < sayi; i++) {
			Kayit k = halka[(bas - 1 - i + 2 * halka.length) % halka.length];
			if (k.zaman() <= sinir || k.boyut() != e.level().dimension()) break;
			toplam += k.kayip();
		}
		return toplam;
	}

	public int kayitSayisi() {
		return sayi;
	}

	public void sifirla() {
		java.util.Arrays.fill(halka, null);
		bas = 0;
		sayi = 0;
	}
}
