package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.SavasSayisiPayload;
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
 * Uçan savaş sayıları (Ar-Ge 23 A4), sunucu tarafı. {@link Hasar#ver} ve {@link Hasar#birimden} hattın sonunda gerçek kaybı
 * (kalkan dahil) ve türü bildirir; iyileşme {@code mixin/IyilesmeSayisiMixin}'den (can yenilenmesi hariç: {@link #yenilenme}).
 * Alıcılar: hasarı veren oyuncu (hedef onun istemcisine gönderiliyorsa: {@link Sis#izleyenAlir}, görünmezlik) ve hasarı alan /
 * iyileşen oyuncu. Aynı tick'te aynı hedefe aynı türden gelenler toplanır; tick sonunda oyuncu başına tek paket.
 * Kritik işareti istemcide vuruş hissinden ({@code VurusPayload.KRITIK}) gelir. Ayarlar {@code gorunum.json → savasSayilari}.
 */
public final class SavasSayilari {
	private static final JsonObject AYAR = BirimGorunumu.ayar().getAsJsonObject("savasSayilari");
	private static final double IYILESME_EN_AZ = AYAR.get("iyilesmeEnAz").getAsDouble();
	private static final double MENZIL = AYAR.get("menzil").getAsDouble();

	private record Anahtar(int hedef, int tur, boolean aldim) {}

	private static final Map<ServerPlayer, Map<Anahtar, float[]>> BEKLEYEN = new LinkedHashMap<>();
	private static int yenilenmeDerinlik;
	/** Testler için: gönderilen olay sayısı. */
	public static int gonderilen;

	private SavasSayilari() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SavasSayilari::gonder);
	}

	/** Can yenilenmesi (StatMotoru): içindeki iyileşmeler sayı olarak yazılmaz (LoL'de de yazılmaz). */
	public static void yenilenme(Runnable r) {
		yenilenmeDerinlik++;
		try {
			r.run();
		} finally {
			yenilenmeDerinlik--;
		}
	}

	/** Hasar hattının sonu: {@code kayip} hedefin ölçeğinde gerçek kayıp (can + kalkan). */
	public static void hasar(LivingEntity kaynak, LivingEntity hedef, float kayip, Hasar.Tur tur) {
		if (kayip <= 0 || hedef.level().isClientSide()) return;
		int t = switch (tur) {
			case FIZIKSEL -> SavasSayisiPayload.FIZIKSEL;
			case BUYU -> SavasSayisiPayload.BUYU;
			case GERCEK -> SavasSayisiPayload.GERCEK;
		};
		float lol = (float) Hasar.lolCan(hedef, kayip);
		if (kaynak instanceof ServerPlayer p && p != hedef && aliciMi(p) && p.distanceToSqr(hedef) <= MENZIL * MENZIL
				&& !hedef.isInvisibleTo(p) && Sis.izleyenAlir(p, hedef)) {
			ekle(p, new Anahtar(hedef.getId(), t, false), lol, hedef);
		}
		if (hedef instanceof ServerPlayer h && aliciMi(h)) ekle(h, new Anahtar(h.getId(), t, true), lol, hedef);
	}

	/** İyileşme ({@code IyilesmeSayisiMixin}): {@code miktar} hedefin ölçeğinde gerçekten dolan can. */
	public static void iyilesme(LivingEntity e, float miktar) {
		if (yenilenmeDerinlik > 0 || miktar <= 0 || !(e instanceof ServerPlayer p) || !aliciMi(p)) return;
		float lol = (float) Hasar.lolCan(e, miktar);
		if (lol < IYILESME_EN_AZ) return;
		ekle(p, new Anahtar(p.getId(), SavasSayisiPayload.IYILESME, false), lol, e);
	}

	private static boolean aliciMi(ServerPlayer p) {
		return !(p instanceof FakePlayer) && ServerPlayNetworking.canSend(p, SavasSayisiPayload.TYPE);
	}

	private static void ekle(ServerPlayer alici, Anahtar a, float lol, LivingEntity hedef) {
		float[] v = BEKLEYEN.computeIfAbsent(alici, x -> new LinkedHashMap<>()).computeIfAbsent(a,
				x -> new float[] {0, (float) hedef.getX(), (float) (hedef.getY() + hedef.getBbHeight() * 0.8), (float) hedef.getZ()});
		v[0] += lol;
	}

	private static void gonder(MinecraftServer sv) {
		if (BEKLEYEN.isEmpty()) return;
		for (Map.Entry<ServerPlayer, Map<Anahtar, float[]>> en : BEKLEYEN.entrySet()) {
			ServerPlayer p = en.getKey();
			if (p.isRemoved() || p.connection == null) continue;
			List<SavasSayisiPayload.Olay> l = new ArrayList<>();
			for (Map.Entry<Anahtar, float[]> o : en.getValue().entrySet()) {
				int miktar = Math.round(o.getValue()[0]);
				if (miktar <= 0 || l.size() >= 256) continue;
				Anahtar a = o.getKey();
				l.add(new SavasSayisiPayload.Olay(a.hedef(), a.tur(), miktar, a.aldim(), o.getValue()[1], o.getValue()[2], o.getValue()[3]));
			}
			if (l.isEmpty()) continue;
			ServerPlayNetworking.send(p, new SavasSayisiPayload(l));
			gonderilen += l.size();
		}
		BEKLEYEN.clear();
	}

	/** Maç başı/sonu, test sıfırlama: bekleyenler gitmez. */
	public static void temizle() {
		BEKLEYEN.clear();
		gonderilen = 0;
		yenilenmeDerinlik = 0;
	}

	static { MacDurumu.kaydet("SavasSayilari", SavasSayilari::temizle); } // sıfırlama defteri
}
