package com.kuzencraft.sampiyonlar.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Tuşlarımızı başka modların çakışmasına dayanıklı okur. Minecraft aynı tuşa bağlı bütün atamalara basışı iletir; ama
 * bazı modlar kendi atamasını işlerken basışı tüketiyor. Simple Voice Chat'in H ("simgeleri gizle") ve N ("sesli sohbeti
 * kapat") tuşları yüzünden sihirdar büyüsü 2 ve atış modu hiç çalışmıyordu (kullanıcının kurulumu, 14 Kasım 2026;
 * BuyuTest Voice Chat ile kırıldı). Burada {@code consumeClick} yanında klavyenin gerçek durumundaki yeni basış da sayılır.
 * Yalnız oyun ekranında (açık ekran / sohbet yokken) gerçek duruma bakılır: sohbete yazılan harf yetenek atmaz.
 */
public final class TusOku {
	private static final Map<KeyMapping, Boolean> ONCEKI = new HashMap<>();

	private TusOku() {}

	/**
	 * Bu tick'te tuşa yeni basıldı mı: 1 ya da 0 (her tick, her tuş için bir kez çağrılmalı). Yalnız yükselen kenar
	 * sayılır: vanilya tuş tekrarı (basılı tutunca işletim sisteminin gönderdiği tekrar olayları,
	 * {@code KeyboardHandler.keyPress} → {@code KeyMapping.click}) de tık üretir; eskiden her tık bir yetenek paketi
	 * oluyordu, basılı tutunca paket yağıyor ve tekrar kullanımlı yetenek kendiliğinden ikinci kez atılabiliyordu (H6).
	 */
	public static int basis(KeyMapping k) {
		int n = 0;
		while (k.consumeClick()) n++;
		boolean simdi = k.isDown() || gercekBasili(k);
		boolean once = ONCEKI.getOrDefault(k, false);
		// Atama basışı saydıysa tuş bırakılana kadar gerçek durum yeni basış sayılmaz (klavye durumu bir tick geç
		// gelebiliyor; yoksa tek basış iki kez sayılıyordu: geri çağırma başlayıp hemen iptal oluyordu)
		ONCEKI.put(k, simdi || n > 0);
		if (once) return 0; // basılı tutuluyor: tekrar tıkları yeni basış değil
		return n > 0 || simdi ? 1 : 0;
	}

	/**
	 * Tuşu "zaten basılı" say: ekranın kendisi işlediği basış (ör. dükkânı P ile kapatma) ekran kapanınca oyunda yeni basış
	 * sayılmasın (yoksa hâlâ basılı P dükkânı hemen yeniden açar).
	 */
	public static void basiliSay(KeyMapping k) {
		ONCEKI.put(k, true);
	}

	/** Tuş basılı mı (atama ya da klavyenin gerçek durumu). */
	public static boolean basili(KeyMapping k) {
		return k.isDown() || gercekBasili(k);
	}

	private static boolean gercekBasili(KeyMapping k) {
		if (Minecraft.getInstance().gui.screen() != null) return false;
		InputConstants.Key tus = KeyMappingHelper.getBoundKeyOf(k);
		if (tus.getType() != InputConstants.Type.KEYBOARD || tus.equals(InputConstants.UNKNOWN)) return false;
		return InputConstants.isKeyDown(tus.getValue());
	}
}
