package com.kuzencraft.sampiyonlar.network;

import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;

/**
 * Düzenli durum paketleri (sis, minimap, envanter, stat) için "değiştiyse gönder" (Ar-Ge 8 P4): her oyuncuya son giden içerik
 * saklanır; aynıysa paket atlanır. Yine de {@link #TAZELE} tick'te bir aynısı gönderilir (istemci durumunu kendi sıfırladıysa
 * en geç o kadar sonra düzelir). Kayıt {@link ServerPlayer} nesnesine bağlıdır: yeniden bağlanan ya da başka dünyaya giren
 * oyuncu (yeni nesne, istemcide {@code IstemciDurumu.sifirla}) ilk pakette tam gönderim alır. Yalnız sunucu iş parçacığı.
 */
public final class DegisinceGonder {
	/** Değişmese de yeniden gönderme aralığı (tick). */
	public static final int TAZELE = 40;

	private record Son(Object icerik, int tick) {}

	private final Map<ServerPlayer, Son> son = new WeakHashMap<>();

	/**
	 * Bu içerik bu oyuncuya şimdi gönderilmeli mi? Evet derse gönderilmiş sayılır (çağıran gönderir).
	 * @param icerik karşılaştırılacak içerik (equals; payload record'u ya da içindeki küme)
	 * @param simdi sunucu tick'i
	 */
	public boolean gerekli(ServerPlayer p, Object icerik, int simdi) {
		Son s = son.get(p);
		if (s != null && simdi - s.tick() < TAZELE && simdi >= s.tick() && Objects.equals(s.icerik(), icerik)) return false;
		son.put(p, new Son(icerik, simdi));
		return true;
	}

	/** Oyuncunun kaydını unut (sonraki çağrı kesin gönderir). */
	public void unut(ServerPlayer p) {
		son.remove(p);
	}

	/** Bütün kayıtları unut (maç sonu, test sıfırlama). */
	public void temizle() {
		son.clear();
	}
}
