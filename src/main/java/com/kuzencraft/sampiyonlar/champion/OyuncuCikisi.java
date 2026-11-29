package com.kuzencraft.sampiyonlar.champion;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Oyuncu sunucudan ayrılırken yapılacak iş: <b>sunucu iş parçacığında</b>, oyuncu henüz dünyadayken ve oyuncu verisi
 * kaydedilmeden önce çalışır ({@code PlayerList.remove}'un başı; Fabric {@link ServerPlayerEvents#LEAVE}).
 * <p>Bu iş için {@code ServerPlayConnectionEvents.DISCONNECT} kullanılmaz: istemci bağlantıyı kapatınca o olay Netty ağ iş
 * parçacığında gelir ({@code Connection.channelInactive}), sunucu o sırada tick atıyor olabilir. Orada dünyaya ya da modun
 * (eşzamansız) haritalarına dokunmak veri yarışıdır; Moonrise varlık eklemeyi "Cannot add entity off-main thread" diye
 * reddeder (kullanıcı, 28 Kasım 2026: düşen beden ağ iş parçacığında ekleniyordu). Dinleyiciyi {@code server.execute} ile
 * ertelemek yalnız oyuncunun kimliğiyle (UUID) yapılan temizliğe yeter: iş, oyuncu kaldırılıp kaydedildikten sonra da
 * koşabilir (sıra garantisi yok).
 * <p>Dinleyiciler kayıt sırasıyla çalışır; birinin hatası ötekileri ve oyuncunun kaldırılmasını durdurmaz
 * ({@link HataKalkani}). Botlar oyuncu listesinden {@code PlayerList.remove} ile çıkmaz: bu olay onlar için gelmez.
 */
public final class OyuncuCikisi {
	private OyuncuCikisi() {}

	/** @param ad hata logundaki yer adı */
	public static void dinle(String ad, Consumer<ServerPlayer> is) {
		ServerPlayerEvents.LEAVE.register(oyuncu -> HataKalkani.calistir("çıkış: " + ad, () -> is.accept(oyuncu)));
	}
}
