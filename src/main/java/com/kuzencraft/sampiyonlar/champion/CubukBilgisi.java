package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.CubukPayload;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.stat.KaynakCubugu;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Şampiyon can çubuğunun bilgisi (Ar-Ge 16 G2 #5): çubuğun solundaki seviye kutusu ve altındaki kaynak çubuğu
 * (mana / enerji / akış / pasif yük: {@link KaynakCubugu}, alt paneldekiyle aynı), LoL'deki gibi bütün şampiyonlarda (dost ve rakip). Can vanilla ile zaten istemcide; seviye ve kaynak sunucuda
 * ({@link Statlar}), {@link #ARALIK} tick'te bir oyuncu başına tek {@link CubukPayload} ile gider, yalnız değişince
 * ({@link DegisinceGonder}).
 * <p>
 * Sis (hile önlemi): listeye yalnız izleyenin istemcisine gönderilen şampiyonlar girer ({@link Sis#izleyenAlir(ServerPlayer,
 * net.minecraft.world.entity.Entity)}: {@code SisPayload} ve varlık takibiyle aynı kural; çalı, sis, görünmezlik). Sisteki
 * rakibin seviyesi ve manası istemciye hiç gitmez; görüşten çıkınca sonraki pakette listeden düşer.
 */
public final class CubukBilgisi {
	/** Gönderme aralığı (tick). */
	public static final int ARALIK = 5;
	/** Bu uzaklıktan (blok) ötedeki şampiyonlar listeye girmez (istemci çubuğu 40 blokta çizer). */
	public static final double MENZIL = 48;

	private static final DegisinceGonder GIDEN = new DegisinceGonder();
	/** Son giden liste boş olan oyuncular (boş liste bir kez gider; şampiyonsuz dünyada paket yok: sessiz mod). */
	private static final Set<ServerPlayer> BOS = Collections.newSetFromMap(new WeakHashMap<>());

	private CubukBilgisi() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 2) gonder(sv);
		});
		OyuncuCikisi.dinle("çubuk bilgisi", CubukBilgisi::unut);
	}

	/** Herkese (değiştiyse) kendi listesini gönder. */
	public static void gonder(MinecraftServer sv) {
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, CubukPayload.TYPE)) continue;
			List<CubukPayload.Satir> l = satirlar(o);
			if (l.isEmpty()) {
				if (!BOS.add(o)) continue;
				GIDEN.unut(o);
			} else {
				BOS.remove(o);
				if (!GIDEN.gerekli(o, l, simdi)) continue;
			}
			ServerPlayNetworking.send(o, new CubukPayload(l));
		}
	}

	/** Bu izleyenin istemcisine gidecek satırlar (kendisi hariç; sis ve görünmezlik süzülmüş, kimliğe göre sıralı). */
	public static List<CubukPayload.Satir> satirlar(ServerPlayer o) {
		List<CubukPayload.Satir> l = new ArrayList<>();
		for (ServerPlayer p : o.level().players()) {
			if (p == o || !p.isAlive() || p.isSpectator() || p.distanceToSqr(o) > MENZIL * MENZIL) continue;
			if (p.isInvisibleTo(o) || !Sis.izleyenAlir(o, p)) continue;
			CubukPayload.Satir s = satir(p);
			if (s != null) l.add(s);
		}
		l.sort(java.util.Comparator.comparingInt(CubukPayload.Satir::kimlik));
		return l;
	}

	/** Şampiyonun satırı; şampiyonu yoksa null. */
	public static CubukPayload.Satir satir(ServerPlayer p) {
		PlayerState s = AbilityManager.durum(p);
		if (s == null) return null;
		KaynakCubugu.Deger k = KaynakCubugu.hesapla(p, s);
		return new CubukPayload.Satir(p.getId(), s.statlar.seviye, k.tur().ordinal(), k.deger(), k.maks());
	}

	/** Oyuncunun kaydını unut (çıkış; sonraki gönderim tam). */
	public static void unut(ServerPlayer p) {
		GIDEN.unut(p);
		BOS.remove(p);
	}

	/** Bütün kayıtlar (maç başı/sonu, test sıfırlama): sonraki gönderim herkese tam. */
	public static void temizle() {
		GIDEN.temizle();
		BOS.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("CubukBilgisi", CubukBilgisi::temizle); } // sıfırlama defteri
}
