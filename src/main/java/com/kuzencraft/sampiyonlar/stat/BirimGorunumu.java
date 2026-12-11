package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.BuyuKalkani;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.OyuncuCikisi;
import com.kuzencraft.sampiyonlar.mac.BaronEliMinyon;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.GeriCagir;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Orman;
import com.kuzencraft.sampiyonlar.mac.OrmanCanavari;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.GorunumPayload;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Birimlerin dışarıdan görünen durumu (Ar-Ge 23 ortak veri hattı; A3 halkalar, A5 KK çubuğu, A6 can çubuğu, A9 sabır,
 * A11 "görüldün"). {@link #aralik} tick'te bir oyuncu başına tek {@link GorunumPayload}, yalnız değişince
 * ({@link DegisinceGonder}). Kaynaklar yalnız okunur: orman güçleri ({@link Orman#gucuVar}), Baron Eli / Ejderha Yönü
 * ({@link Epikler}), büyü siperi (Banshee / Gecenin Kıyısı: {@code buyuSavar} pasifi hazır; {@link BuyuKalkani}),
 * KK ({@link KitleKontrol#kkDurumu}), Ağır Yara ({@code iyilesmeAzaltma} bonusu), kalkanlar (emilim; büyü hasarı kalkanları).
 * <p>
 * Sis (hile önlemi): satıra yalnız izleyenin istemcisine gönderilen birimler girer ({@link Sis#izleyenAlir(ServerPlayer,
 * net.minecraft.world.entity.Entity)}, görünmezlik); kendi satırı her zaman. İnfaz eşiği izleyene göredir (kendi Ejderha
 * Yönü'nün / Tahsildar'ının rakip şampiyondaki eşiği). Değerler {@code data/sampiyonlar/gorunum.json}.
 */
public final class BirimGorunumu {
	private static final JsonObject AYAR = oku();
	/** Gönderme aralığı (tick). */
	public static final int ARALIK = AYAR.get("aralik").getAsInt();
	/** Bu uzaklıktan (blok) ötedeki birimler listeye girmez. */
	public static final double MENZIL = AYAR.get("menzil").getAsDouble();

	private static final DegisinceGonder GIDEN = new DegisinceGonder();
	/** Son giden liste boş olan oyuncular (boş liste bir kez gider; sessiz mod). */
	private static final Set<ServerPlayer> BOS = Collections.newSetFromMap(new WeakHashMap<>());
	/** KK'nin toplam süresi: birim → {tür, bitiş, toplam} (KK yenilenince / uzayınca toplam baştan). */
	private static final Map<LivingEntity, long[]> KK_TOPLAM = new WeakHashMap<>();

	private BirimGorunumu() {}

	private static JsonObject oku() {
		try (InputStream in = BirimGorunumu.class.getResourceAsStream("/data/sampiyonlar/gorunum.json")) {
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (Exception e) {
			throw new IllegalStateException("gorunum.json okunamadı", e);
		}
	}

	/** Ayar dosyası ({@code data/sampiyonlar/gorunum.json}); istemci de okur. */
	public static JsonObject ayar() {
		return AYAR;
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 3) gonder(sv);
		});
		OyuncuCikisi.dinle("birim görünümü", BirimGorunumu::unut);
	}

	/** Herkese (değiştiyse) kendi listesini gönder. */
	public static void gonder(MinecraftServer sv) {
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, GorunumPayload.TYPE)) continue;
			GorunumPayload p = paket(o);
			if (p.satirlar().isEmpty() && p.canavarlar().isEmpty()) {
				if (!BOS.add(o)) continue;
				GIDEN.unut(o);
			} else {
				BOS.remove(o);
				if (!GIDEN.gerekli(o, p, simdi)) continue;
			}
			ServerPlayNetworking.send(o, p);
		}
	}

	/** Bu izleyenin istemcisine gidecek paket (sis süzülmüş, kimliğe göre sıralı). */
	public static GorunumPayload paket(ServerPlayer o) {
		List<GorunumPayload.Satir> satirlar = new ArrayList<>();
		List<GorunumPayload.Canavar> canavarlar = new ArrayList<>();
		AABB alan = o.getBoundingBox().inflate(MENZIL);
		for (ServerPlayer p : o.level().players()) {
			if (p != o && (!p.isAlive() || p.isSpectator() || p.distanceToSqr(o) > MENZIL * MENZIL || !gorur(o, p))) continue;
			if (p != o && AbilityManager.durum(p) == null) continue;
			ekle(satirlar, satir(o, p));
		}
		for (LivingEntity e : o.level().getEntitiesOfClass(LivingEntity.class, alan,
				x -> x instanceof Kukla || x instanceof Minyon || x instanceof OrmanCanavari)) {
			if (!e.isAlive() || !gorur(o, e)) continue;
			if (e instanceof OrmanCanavari m) {
				GorunumPayload.Canavar c = canavar(m);
				if (c != null) canavarlar.add(c);
				continue;
			}
			ekle(satirlar, satir(o, e));
		}
		satirlar.sort(Comparator.comparingInt(GorunumPayload.Satir::kimlik));
		canavarlar.sort(Comparator.comparingInt(GorunumPayload.Canavar::kimlik));
		return new GorunumPayload(satirlar, canavarlar);
	}

	private static boolean gorur(ServerPlayer o, LivingEntity e) {
		return !e.isInvisibleTo(o) && Sis.izleyenAlir(o, e);
	}

	private static void ekle(List<GorunumPayload.Satir> l, GorunumPayload.Satir s) {
		if (s != null) l.add(s);
	}

	/** Birimin satırı (izleyene göre); gösterilecek bir şey yoksa null. */
	public static GorunumPayload.Satir satir(ServerPlayer o, LivingEntity e) {
		int bit = 0;
		if (e instanceof ServerPlayer p) {
			if (Orman.gucuVar(p, "mavi")) bit |= GorunumPayload.MAVI;
			if (Orman.gucuVar(p, "kirmizi")) bit |= GorunumPayload.KIRMIZI;
			if (Epikler.baronEli(p)) {
				bit |= GorunumPayload.BARON;
				if (GeriCagir.kanalda(p)) bit |= GorunumPayload.GUCLU_DONUS;
			}
			if (Epikler.yonVar(p)) bit |= GorunumPayload.YON;
			if (siperHazir(p)) bit |= GorunumPayload.BUYU_SIPERI;
			if (p == o && Sis.goruldu(p)) bit |= GorunumPayload.GORULDUN;
		}
		if (BuyuKalkani.aktif(e)) bit |= GorunumPayload.BUYU_SIPERI;
		if (e instanceof Minyon m && BaronEliMinyon.guclu(m)) bit |= GorunumPayload.BARON_MINYON;
		Statlar st = Hasar.statlar(e);
		if (st != null && st.bonus("iyilesmeAzaltma") > 0) bit |= GorunumPayload.AGIR_YARA;
		KitleKontrol.KkDurumu kk = KitleKontrol.kkDurumu(e);
		long bitis = 0;
		int toplam = 0;
		long simdi = e.level().getGameTime();
		if (kk.tur() != KitleKontrol.KkTuru.YOK) {
			bitis = simdi + kk.kalan();
			long[] k = KK_TOPLAM.get(e);
			if (k == null || k[0] != kk.tur().ordinal() || bitis > k[1] + 1 || k[1] < simdi) {
				k = new long[] {kk.tur().ordinal(), bitis, kk.kalan()};
				KK_TOPLAM.put(e, k);
			}
			bitis = k[1];
			toplam = (int) k[2];
		} else {
			KK_TOPLAM.remove(e);
		}
		int infaz = (int) Math.round(infazEsigi(o, e) * 1000);
		float kalkan = Math.max(0, e.getAbsorptionAmount());
		float buyu = (float) BuyuKalkani.kalan(e);
		if (e instanceof ServerPlayer p && AbilityManager.durum(p) != null) {
			buyu += (float) (EsyaPasifleri.durum(p).buyuKalkani + EsyaPasifleriFiziksel.durum(p).buyuKalkani);
		}
		if (bit == 0 && toplam == 0 && infaz == 0 && kalkan <= 0 && buyu <= 0) return null;
		return new GorunumPayload.Satir(e.getId(), bit, kk.tur().ordinal(), bitis, toplam, infaz, kalkan, buyu, 0F);
	}

	/** Banshee'nin Duvağı / Gecenin Kıyısı ({@code buyuSavar}) büyü siperi hazır mı? */
	private static boolean siperHazir(ServerPlayer p) {
		if (EsyaPasifleri.pasif(p, "buyuSavar") == null) return false;
		return p.level().getGameTime() >= EsyaPasifleriFiziksel.durum(p).bozmaHazir;
	}

	/**
	 * İzleyenin bu birimdeki infaz eşiği (can oranı; yoksa 0): Ejderha Yönü (json {@code epik.kadim.yon.infazEsik}) ve
	 * Tahsildar'ın Ölüm pasifi ({@code infaz} tipi, {@code esik}); yalnız rakip şampiyonlarda (kukla şampiyon sayılır).
	 */
	public static double infazEsigi(ServerPlayer o, LivingEntity e) {
		if (e == o || !Katilim.sampiyonMu(e) || !KitleKontrol.dusmanMi(o, e)) return 0;
		double esik = 0;
		if (Epikler.yonVar(o)) esik = LolVeri.epik().getAsJsonObject("kadim").getAsJsonObject("yon").get("infazEsik").getAsDouble();
		EsyaPasifleri.Pasif x = EsyaPasifleri.pasif(o, "infaz");
		if (x != null) esik = Math.max(esik, x.d("esik"));
		return esik;
	}

	/** Saldırıya geçmiş ya da dönen orman canavarı; bekleyende null (çubuk ve halka yok). */
	public static GorunumPayload.Canavar canavar(OrmanCanavari m) {
		if (m.hedef() == null && !m.donuyor()) return null;
		var ev = m.ev();
		return new GorunumPayload.Canavar(m.getId(), (float) ev.x, (float) ev.y, (float) ev.z, (float) m.tasma(),
				m.hedef() == null ? -1 : m.hedef().getId(), m.donuyor());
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
		KK_TOPLAM.clear();
	}

	static { MacDurumu.kaydet("BirimGorunumu", BirimGorunumu::temizle); } // sıfırlama defteri
}
