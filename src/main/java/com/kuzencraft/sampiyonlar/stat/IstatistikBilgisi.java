package com.kuzencraft.sampiyonlar.stat;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.LolBirimi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.IncelePayload;
import com.kuzencraft.sampiyonlar.network.IstatistikPayload;
import com.kuzencraft.sampiyonlar.network.PaketSiniri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * İstatistik kutusu (Ar-Ge 17 A1; LoL'deki alt sol istatistik paneli): oyuncunun saldırı gücü, yetenek gücü, zırh, büyü
 * direnci, saldırı hızı, yetenek hızı, kritik şansı ve hareket hızı ({@link Statlar}); bir de istemcinin bildirdiği
 * incelenen birimin ({@link IncelePayload}: nişangahtaki şampiyon, minyon, canavar) aynı değerleri. {@link #ARALIK} tick'te
 * bir, oyuncu başına tek {@link IstatistikPayload}, yalnız değişince ({@link DegisinceGonder}).
 * <p>
 * Sessiz mod: şampiyonu olmayana paket gitmez. Sis (hile önlemi): incelenen birim her gönderimde {@link Sis#izleyenAlir}
 * ve görünmezlikten geçer (can çubuğu bilgisiyle aynı kural, {@code champion/CubukBilgisi}); görülmeyen rakibin değeri
 * gitmez, seçim düşer.
 */
public final class IstatistikBilgisi {
	/** Gönderme aralığı (tick). */
	public static final int ARALIK = 5;
	/** Bu uzaklıktan (blok) ötedeki birim incelenemez. */
	public static final double MENZIL = 48;

	private static final DegisinceGonder GIDEN = new DegisinceGonder();
	/** Oyuncunun incelediği birimin varlık kimliği (yalnız sunucu iş parçacığı). */
	private static final Map<ServerPlayer, Integer> INCELENEN = new WeakHashMap<>();

	private IstatistikBilgisi() {}

	public static void init() {
		PaketSiniri.al(IncelePayload.TYPE, (payload, p) -> incele(p, payload.kimlik()));
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 3) gonder(sv);
		});
		com.kuzencraft.sampiyonlar.champion.OyuncuCikisi.dinle("istatistik bilgisi", IstatistikBilgisi::unut);
	}

	/** İstemci incelenen birimi bildirdi (-1: bırak). */
	public static void incele(ServerPlayer p, int kimlik) {
		if (kimlik < 0 || kimlik == p.getId()) INCELENEN.remove(p);
		else INCELENEN.put(p, kimlik);
	}

	/** Herkese (değiştiyse) kendi paketini gönder. */
	public static void gonder(MinecraftServer sv) {
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, IstatistikPayload.TYPE)) continue;
			IstatistikPayload paket = paket(o);
			if (paket == null) {
				INCELENEN.remove(o);
				continue;
			}
			if (GIDEN.gerekli(o, paket, simdi)) ServerPlayNetworking.send(o, paket);
		}
	}

	/** Bu oyuncuya gidecek paket; şampiyonu yoksa null (sessiz mod). */
	public static IstatistikPayload paket(ServerPlayer o) {
		PlayerState s = AbilityManager.durum(o);
		if (s == null || s.statlar == null) return null;
		int hedef = -1;
		List<Integer> hd = List.of();
		Integer k = INCELENEN.get(o);
		if (k != null) {
			List<Integer> d = hedefDegerleri(o, o.level().getEntity(k));
			if (d == null) INCELENEN.remove(o);
			else {
				hedef = k;
				hd = d;
			}
		}
		return new IstatistikPayload(degerler(s.statlar), hedef, hd, ekDegerler(s.statlar));
	}

	/** Şampiyonun değerleri (LoL sırası). */
	public static List<Integer> degerler(Statlar st) {
		List<Integer> l = new ArrayList<>(IstatistikPayload.SAYI);
		l.add((int) Math.round(st.ad()));
		l.add((int) Math.round(st.ap()));
		l.add((int) Math.round(st.zirh()));
		l.add((int) Math.round(st.buyuDirenci()));
		l.add((int) Math.round(st.saldiriHizi() * 100));
		l.add((int) Math.round(st.yetenekHizi()));
		l.add((int) Math.round(st.kritik() * 100));
		l.add((int) Math.round(st.hareketHizi()));
		return l;
	}

	/**
	 * Genişletilmiş panelin değerleri (Ar-Ge 23 A8; {@link IstatistikPayload#EK_ADLARI} sırası): hasar hesabının
	 * ({@code Hasar}) okuduğu bonuslarla aynı kaynaktan; yüzdeler ×10, yenilenmeler 5 sn'lik ×10.
	 */
	public static List<Integer> ekDegerler(Statlar st) {
		List<Integer> l = new ArrayList<>(IstatistikPayload.EK_SAYI);
		l.add((int) Math.round(st.bonus("olumculluk")));
		l.add((int) Math.round(Math.min(1, st.bonus("yuzdeZirhDelme")) * 1000));
		l.add((int) Math.round(st.bonus("buyuDelme")));
		l.add((int) Math.round(Math.min(1, st.bonus("yuzdeBuyuDelme")) * 1000));
		l.add((int) Math.round(st.bonus("canCalma") * 1000));
		l.add((int) Math.round(st.bonus("tumCanCalma") * 1000));
		l.add((int) Math.round(st.sebat() * 1000));
		l.add((int) Math.round(st.menzil()));
		l.add((int) Math.round(st.bonus("iyilestirmeGucu") * 1000));
		l.add((int) Math.round(st.canYenileme() * 10));
		l.add((int) Math.round(st.manaYenileme() * 10));
		// Kritik hasarı: eşya pasiflerinin vuruş hesabıyla aynı ((taban + bonus) × şampiyon çarpanı)
		l.add((int) Math.round((LolVeri.ekonomi().get("kritikHasarTaban").getAsDouble() + st.bonus("kritikHasari")) * st.kritikHasarCarpani() * 1000));
		return l;
	}

	/**
	 * İzleyenin görebildiği birimin değerleri; göremiyorsa, uzaksa ya da değerleri olan bir birim değilse null. Şampiyon:
	 * hepsi; LoL ölçekli birim ({@link LolBirimi}: minyon, canavar, kukla): saldırı gücü (varsa), zırh, büyü direnci.
	 */
	public static List<Integer> hedefDegerleri(ServerPlayer o, Entity e) {
		if (!gorunurHedef(o, e)) return null;
		if (e instanceof ServerPlayer p) {
			if (p.isSpectator()) return null;
			PlayerState s = AbilityManager.durum(p);
			return s == null || s.statlar == null ? null : degerler(s.statlar);
		}
		if (e instanceof LolBirimi b) {
			List<Integer> l = new ArrayList<>(Collections.nCopies(IstatistikPayload.SAYI, IstatistikPayload.BILINMIYOR));
			double sg = b.sg();
			if (!Double.isNaN(sg)) l.set(IstatistikPayload.SG, (int) Math.round(sg));
			l.set(IstatistikPayload.ZIRH, (int) Math.round(b.zirh()));
			l.set(IstatistikPayload.BD, (int) Math.round(b.buyuDirenci()));
			return l;
		}
		return null;
	}

	/**
	 * İncelenen birim izleyene gösterilebilir mi (yaşıyor, aynı dünyada, menzilde, görünmez değil, sis kuralı): istatistik
	 * kutusu ve etki çubuğu ({@code EtkiListesi}) aynı süzgeçten geçer.
	 */
	public static boolean gorunurHedef(ServerPlayer o, Entity e) {
		if (e == null || e == o || !(e instanceof LivingEntity le) || !le.isAlive() || e.level() != o.level()) return false;
		if (e instanceof ServerPlayer p && p.isSpectator()) return false;
		return e.distanceToSqr(o) <= MENZIL * MENZIL && !e.isInvisibleTo(o) && Sis.izleyenAlir(o, e);
	}

	/** Oyuncunun incelediği birimin kimliği (yoksa -1). */
	public static int incelenen(ServerPlayer o) {
		Integer k = INCELENEN.get(o);
		return k == null ? -1 : k;
	}

	/** Oyuncunun kaydını unut (çıkış). */
	public static void unut(ServerPlayer p) {
		GIDEN.unut(p);
		INCELENEN.remove(p);
	}

	/** Bütün kayıtlar (maç başı/sonu, test sıfırlama). */
	public static void temizle() {
		GIDEN.temizle();
		INCELENEN.clear();
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.kaydet("IstatistikBilgisi", IstatistikBilgisi::temizle); } // sıfırlama defteri
}
