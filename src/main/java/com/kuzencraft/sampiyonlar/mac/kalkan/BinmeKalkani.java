package com.kuzencraft.sampiyonlar.mac.kalkan;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Vadi kalkanı, binme katmanı ({@link KalkanAyari#BINME}; 21 Kasım geri bildirimi G3-7): başka bir mod basamağa sağ tıklayan
 * oyuncuyu kendi oturak varlığına bindiriyordu ("Press Left Control to dismount"); oturan oyuncu duvarın üstüne çıkabiliyordu.
 * Genel kural (mod adına özel kod yok): kalkan altındaki oyuncu (bot dahil) yalnız {@code sampiyonlar} (ve
 * {@code sunucu.izinliAdAlanlari}) ad alanlı varlıklara biner (Paralı Gözcü gibi); başka modun oturağına, ata, tekneye,
 * maden arabasına binemez. Kapı: {@code mixin/KalkanBinmeMixin} ({@code Entity.startRiding}); kapıyı aşan bir yol olursa
 * (doğrudan yolcu ekleyen mod, kalkana girerken zaten binmiş olmak) her tick sonunda indirilir.
 */
public final class BinmeKalkani {
	private BinmeKalkani() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(BinmeKalkani::tick);
	}

	/** Bu varlığa kalkan altında binilebilir mi: ad alanı {@code sampiyonlar} ya da izinli. */
	public static boolean serbest(Entity arac) {
		Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(arac.getType());
		return KalkanAyarlari.modSerbest(id.getNamespace());
	}

	/** Mixin kapısı: kalkan altındaki oyuncu bu varlığa binemez mi? (Engellenirse sayılır, ilk kez konsola yazılır.) */
	public static boolean engelle(ServerPlayer p, Entity arac) {
		if (!KalkanAyari.katman(KalkanAyari.BINME) || !Kalkan.kalkanda(p) || serbest(arac)) return false;
		Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(arac.getType());
		Kalkan.engellendi(Kalkan.ENGELLENEN_ETKILESIM, id.getNamespace(), "binme: " + id);
		return true;
	}

	/** Kalkan altında yabancı bir varlığa binmiş oyuncu (kapıdan önce binmiş ya da kapıyı aşan yol) iner. */
	static void tick(MinecraftServer sv) {
		if (!KalkanAyari.katman(KalkanAyari.BINME)) return;
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			Entity arac = p.getVehicle();
			if (arac == null || !Kalkan.kalkanda(p) || serbest(arac)) continue;
			Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(arac.getType());
			Kalkan.engellendi(Kalkan.ENGELLENEN_ETKILESIM, id.getNamespace(), "binme: " + id);
			p.stopRiding();
		}
	}
}
