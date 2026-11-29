package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.SurumKontrol;
import com.kuzencraft.sampiyonlar.network.SurumPayload;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Sürüm el sıkışmasının istemci yanı: sunucu sürümünü yollayınca kendi sürümüyle cevap verir (karşılaştırma sunucuda).
 * İstemci ayrıca kendisi de uyarır (Ar-Ge 9 M7): sunucunun sürümü farklıysa ya da sunucudaki mod sürüm denetiminden eskiyse
 * (mod kanalları var, sürüm kanalı yok: o sunucu kimseyi atmaz) sohbete çevrilmiş uyarı yazar. Modsuz sunucuda sessizdir.
 */
public final class SurumIstemci {
	private SurumIstemci() {}

	/** Son bağlanılan sunucunun bildirdiği sürüm (testler için). */
	public static volatile String sunucuSurumu;
	/** Testler için: sohbete yazılan son sürüm uyarısının anahtarı (yoksa null). */
	public static volatile String sonUyari;
	/** Testler: true iken sürüm paketine cevap verilmez (cevabı yutan istemci taklidi; sunucu zaman aşımıyla keser). */
	public static volatile boolean cevapKapali;

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(SurumPayload.TYPE, (payload, context) -> {
			sunucuSurumu = payload.surum();
			if (!cevapKapali) context.responseSender().sendPacket(new SurumPayload(SurumKontrol.SURUM));
			if (!SurumKontrol.SURUM.equals(payload.surum())) {
				uyar(context.client(), "sampiyonlar.surum.sunucu_farkli", payload.surum(), SurumKontrol.SURUM);
			}
		});
		// Mod sunucuda var (yetenek kanalını dinliyor) ama sürüm kanalı yok: sürüm denetiminden eski bir MineLeague
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			if (ClientPlayNetworking.canSend(YetenekKullanPayload.TYPE) && !ClientPlayNetworking.canSend(SurumPayload.TYPE)) {
				uyar(client, "sampiyonlar.surum.sunucu_eski", SurumKontrol.SURUM);
			}
		});
		com.kuzencraft.sampiyonlar.mac.MacDurumu.kanca("SurumIstemci.cevapKapali", () -> cevapKapali = false);
	}

	private static void uyar(Minecraft mc, String anahtar, Object... arg) {
		sonUyari = anahtar;
		mc.gui.hud.getChat().addClientSystemMessage(Component.translatable(anahtar, arg).withStyle(ChatFormatting.YELLOW));
	}

	/** {@link IstemciDurumu}: yeni bağlantıda önceki sunucunun sürümü ve uyarısı kalmasın. */
	static void sifirla() {
		sunucuSurumu = null;
		sonUyari = null;
	}
}
