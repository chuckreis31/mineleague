package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.HasarYonuPayload;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Kendi durumum (Ar-Ge 27 C, LoL "Screen flash on damage"): hasar alan oyuncuya tick sonunda tek {@link HasarYonuPayload}.
 * {@link Hasar#ver} ve {@link Hasar#birimden} hattın sonunda gerçek kaybı bildirir; aynı tick'teki vuruşlar toplanır, aynı
 * kaynaktan gelen yön bir kez gider.
 * <p><b>Sis/adalet:</b> yön yalnız kaynak o an sana görünürken gider ({@link #gorunur}: görünmezlik, sis/çalı ve
 * {@code Gorunmezlik.gizliMi}; {@code OtomatikSaldiri.hedefOlabilir}'in görüş ölçütüyle aynı). Görünmeyen kaynaktan yalnız
 * yönsüz kayıp oranı gider (ekran kenarı parlar, ok çizilmez). Varlık kimliği ve konum gitmez.
 */
public final class HasarYonu {
	private static final class Birikim {
		float kayip;
		float azami = 1;
		final Map<Integer, Float> yonler = new LinkedHashMap<>();
	}

	private static final Map<ServerPlayer, Birikim> BEKLEYEN = new LinkedHashMap<>();
	/** Testler için: yönlü ve yönsüz (görünmeyen kaynak) hasar olayı sayısı, gönderilen paket sayısı. */
	public static int yonlu, yonsuz, gonderilen;

	private HasarYonu() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(HasarYonu::gonder);
	}

	/** Hasar hattının sonu: {@code kayip} hedefin ölçeğinde gerçek kayıp (can + kalkan). */
	public static void hasar(LivingEntity kaynak, LivingEntity hedef, float kayip) {
		if (kayip <= 0 || !(hedef instanceof ServerPlayer h) || h instanceof FakePlayer || h.level().isClientSide()) return;
		if (!ServerPlayNetworking.canSend(h, HasarYonuPayload.TYPE)) return;
		Birikim b = BEKLEYEN.computeIfAbsent(h, x -> new Birikim());
		b.kayip += kayip;
		b.azami = Math.max(1, h.getMaxHealth());
		if (kaynak != null && kaynak != h && gorunur(h, kaynak)) {
			double dx = kaynak.getX() - h.getX(), dz = kaynak.getZ() - h.getZ();
			if (dx * dx + dz * dz > 1.0E-4) {
				b.yonler.put(kaynak.getId(), (float) Math.toDegrees(Math.atan2(-dx, dz)));
				yonlu++;
				return;
			}
		}
		yonsuz++;
	}

	/** Kaynak şu an bu oyuncuya görünür mü (sis, çalı, görünmezlik)? Görünmeyen kaynağın yönü gitmez. */
	public static boolean gorunur(ServerPlayer bakan, LivingEntity kaynak) {
		if (com.kuzencraft.sampiyonlar.champion.Gorunmezlik.gizliMi(bakan, kaynak)) return false;
		return Sis.izleyenAlir(bakan, kaynak) && com.kuzencraft.sampiyonlar.champion.Hedefleme.gorunur(bakan, kaynak);
	}

	private static void gonder(MinecraftServer sv) {
		if (BEKLEYEN.isEmpty()) return;
		for (Map.Entry<ServerPlayer, Birikim> en : BEKLEYEN.entrySet()) {
			ServerPlayer p = en.getKey();
			if (p.isRemoved() || p.connection == null) continue;
			Birikim b = en.getValue();
			List<Float> l = new ArrayList<>(Math.min(HasarYonuPayload.EN_COK, b.yonler.size()));
			for (float y : b.yonler.values()) {
				if (l.size() >= HasarYonuPayload.EN_COK) break;
				l.add(y);
			}
			ServerPlayNetworking.send(p, new HasarYonuPayload(b.kayip / b.azami, l));
			gonderilen++;
		}
		BEKLEYEN.clear();
	}

	/** Maç başı/sonu, test sıfırlama: bekleyenler gitmez. */
	public static void temizle() {
		BEKLEYEN.clear();
		yonlu = 0;
		yonsuz = 0;
		gonderilen = 0;
	}

	static { MacDurumu.kaydet("HasarYonu", HasarYonu::temizle); } // sıfırlama defteri
}
