package com.kuzencraft.sampiyonlar.mac.yerlesim;

import com.kuzencraft.sampiyonlar.KomutDili;
import com.kuzencraft.sampiyonlar.champion.Hareket;
import com.kuzencraft.sampiyonlar.mac.HaritaTanimi;
import com.kuzencraft.sampiyonlar.mac.Izleyiciler;
import com.kuzencraft.sampiyonlar.mac.Lobi;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.VadiBoyutu;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi alanına giriş kuralları (Ar-Ge 13 §4, kullanıcı kararı 5): Vadi <b>normal dünyaya</b> kurulduğunda alanın sınırını
 * geçen oyuncu.
 * <ul>
 *   <li><b>Giriş isteği:</b> maç yokken alana giren oyuncuya sohbette tek satır: lobi açıksa (ve takımda değilse) tıklanır
 *       "Maça katıl" ({@code /vadi katil}); lobi de yoksa op'a tıklanır "Maç başlat" ({@code /vadi baslat} = lobi), op
 *       olmayana "isteğin iletildi" ve çevrimiçi op'lara tıklanır satır. Oyuncu başına {@code mcVadiGirisBeklemesi} sn'de
 *       bir (kenarda gidip gelen sohbeti doldurmaz).</li>
 *   <li><b>Maç sürerken yabancı</b> (kadroda değil; izleyici modunda değil; yaratıcıdaki op = hakem değil): alana giremez,
 *       girdiği kenarın {@code mcVadiItmePayi} blok dışına, güvenli zemine konur (eylem çubuğunda kısa uyarı). Maç başına bir
 *       kez "maç sürüyor, izlemek ister misin? [Maçı izle]" ({@code /vadi izle}, {@link Izleyiciler}). Bot ve başka sahte
 *       oyuncular etkilenmez.</li>
 * </ul>
 * Ayrı Vadi boyutu kurulumunda ({@code /vadi kur onay}) hiçbir şey yapmaz: oraya ışınlanılır, kuralları {@link Izleyiciler}
 * (izleyici modu) ve lobi koyar. Alan sorusu {@link VadiAlani}'dan gelir; testler {@link #testAlani} ile kendi kutusunu verir.
 */
public final class VadiGirisi {
	private VadiGirisi() {}

	/** "Konum Vadi'nin normal dünyadaki alanında mı?" sorusu. */
	@FunctionalInterface
	public interface Alan {
		boolean icinde(ServerLevel level, Vec3 konum);
	}

	/** Gerçek alan: {@link VadiAlani}; ayrı Vadi boyutu bu kuralların dışında. */
	public static final Alan VADI_ALANI = (level, v) -> level.dimension() != VadiBoyutu.ANAHTAR && VadiAlani.icinde(level, v);

	/** Test kancası: null = {@link #VADI_ALANI}. */
	public static Alan testAlani;

	/** Gönderilen giriş mesajının türü. */
	public enum Tur { KATIL, BASLAT, BASLAT_ISTEGI, IZLE }

	/** Testler için: gönderilen giriş mesajı sayısı (op'lara giden bildirim sayılmaz), sonuncusunun türü, itme sayısı. */
	public static int mesajSayisi;
	public static Tur sonMesaj;
	public static int itmeSayisi;

	/** Oyuncunun alan izi: son tick'te içeride miydi, hangi dünyada, son dışarıdaki konumu, son mesaj tick'i. */
	private static final class Iz {
		boolean icerde;
		ServerLevel level;
		Vec3 sonDisari;
		int sonMesaj = Integer.MIN_VALUE / 2;
		boolean izleOnerildi;
	}

	/** Oyuncu → iz. Çıkışta silinmez (yalnız dünyası unutulur): yeniden girişte bekleme sürer. Sunucu duruşunda temizlenir. */
	private static final Map<UUID, Iz> IZLER = new HashMap<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(VadiGirisi::tick);
		VadiSiniri.init(); // maç sürerken kadro alanın dışına çıkamaz (bariyer halkasının yedeği)
		VadiKapilari.init(); // giriş kapısı: maç yokken açık, maçta bariyer
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> server.execute(() -> {
			Iz iz = IZLER.get(handler.getPlayer().getUUID());
			if (iz != null) iz.level = null;
		}));
	}

	private static Alan alan() {
		return testAlani != null ? testAlani : VADI_ALANI;
	}

	/** Maç kurulu (seçim, oyun, maç sonu) ve bu oyuncu alana giremez mi? */
	public static boolean yabanci(ServerPlayer p) {
		if (p instanceof FakePlayer || Mac.asama() == Mac.Asama.BEKLEME || Mac.katilimciMi(p)) return false;
		return !p.isSpectator() && !Izleyiciler.hakem(p);
	}

	private static int bekleme() {
		return (int) Math.round(LolVeri.mac("mcVadiGirisBeklemesi") * 20);
	}

	// --- Tick ----------------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer sv) {
		Alan alan = alan();
		int simdi = sv.getTickCount();
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer) continue; // bot ve başka sahte oyuncu: istemcisi yok, botlar kadroda
			ServerLevel level = p.level();
			Iz iz = IZLER.computeIfAbsent(p.getUUID(), u -> new Iz());
			boolean icerde = p.isAlive() && alan.icinde(level, p.position());
			boolean ayniDunya = iz.level == level;
			boolean girdi = icerde && !(ayniDunya && iz.icerde);
			if (!icerde) iz.sonDisari = p.position();
			else if (!ayniDunya) iz.sonDisari = null; // başka dünyadan / girişte içeride belirdi: girdiği kenar bilinmiyor
			iz.level = level;
			iz.icerde = icerde;
			if (!icerde) continue;
			if (yabanci(p)) {
				disariIt(p, level, alan, iz);
				if (!iz.izleOnerildi) {
					iz.izleOnerildi = true;
					gonder(p, Tur.IZLE);
				}
			} else if (girdi && Mac.asama() == Mac.Asama.BEKLEME && simdi - iz.sonMesaj >= bekleme()) {
				Tur tur = Lobi.acik() ? (Mac.takimdaMi(p) ? null : Tur.KATIL) : Lobi.yetkili(p) ? Tur.BASLAT : Tur.BASLAT_ISTEGI;
				if (tur == null) continue; // lobide zaten takımda
				iz.sonMesaj = simdi;
				gonder(p, tur);
				if (tur == Tur.BASLAT_ISTEGI) oplaraBildir(sv, p);
			}
		}
	}

	// --- Mesajlar ------------------------------------------------------------------------------------------------------

	private static void gonder(ServerPlayer p, Tur tur) {
		mesajSayisi++;
		sonMesaj = tur;
		p.sendSystemMessage(mesaj(p, tur));
	}

	/** Oyuncuya gidecek giriş mesajı (testler tıklanır komutu buradan okur). */
	public static Component mesaj(ServerPlayer p, Tur tur) {
		HaritaTanimi h = HaritaTanimi.alandaki(p.level().getServer()); // metinde alanın haritasının adı (ARAM: kendi adı)
		return switch (tur) {
			case KATIL -> Component.translatable(h.metin("sampiyonlar.vadigiris.lobi_acik"),
					dugme(p, "vadi katil", "sampiyonlar.vadigiris.katil_dugme", "sampiyonlar.vadigiris.katil_ipucu")).withStyle(ChatFormatting.GOLD);
			case BASLAT -> Component.translatable(h.metin("sampiyonlar.vadigiris.mac_yok_op"),
					dugme(p, "vadi baslat", "sampiyonlar.vadigiris.baslat_dugme", "sampiyonlar.vadigiris.baslat_ipucu")).withStyle(ChatFormatting.GOLD);
			case BASLAT_ISTEGI -> Component.translatable(h.metin(opVar(p) ? "sampiyonlar.vadigiris.istek_iletildi" : "sampiyonlar.vadigiris.yonetici_yok"))
					.withStyle(ChatFormatting.GOLD);
			case IZLE -> Component.translatable(h.metin("sampiyonlar.vadigiris.mac_suruyor"),
					dugme(p, "vadi izle", "sampiyonlar.izleyici.izle_dugme", "sampiyonlar.izleyici.izle_ipucu")).withStyle(ChatFormatting.GOLD);
		};
	}

	/** Tıklanır düğme; komut alıcının dilinde (istemcinin komut ağacında yalnız kendi dilinin adı var: KomutDili). */
	private static MutableComponent dugme(ServerPlayer alici, String yol, String metin, String ipucu) {
		String komut = "/" + KomutDili.yol(KomutDili.dil(alici), yol);
		return Component.translatable(metin).withStyle(st -> st.withColor(ChatFormatting.AQUA).withUnderlined(true)
				.withClickEvent(new ClickEvent.RunCommand(komut))
				.withHoverEvent(new HoverEvent.ShowText(Component.translatable(ipucu))));
	}

	private static List<ServerPlayer> oplar(MinecraftServer sv, ServerPlayer haric) {
		List<ServerPlayer> l = new ArrayList<>();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (o != haric && !(o instanceof FakePlayer) && Lobi.yetkili(o)) l.add(o);
		}
		return l;
	}

	private static boolean opVar(ServerPlayer p) {
		return !oplar(p.level().getServer(), p).isEmpty();
	}

	/** Op olmayanın maç isteği: çevrimiçi op'lara tıklanır "Maç başlat" satırı (lobiyi açar, Lobi kuralları). */
	private static void oplaraBildir(MinecraftServer sv, ServerPlayer p) {
		for (ServerPlayer o : oplar(sv, p)) {
			o.sendSystemMessage(Component.translatable(HaritaTanimi.alandaki(sv).metin("sampiyonlar.vadigiris.istek_geldi"), p.getScoreboardName(),
					dugme(o, "vadi baslat", "sampiyonlar.vadigiris.baslat_dugme", "sampiyonlar.vadigiris.baslat_ipucu")).withStyle(ChatFormatting.YELLOW));
		}
	}

	// --- İtme ----------------------------------------------------------------------------------------------------------

	/** Yabancıyı alanın dışına, girdiği kenarın biraz ötesine (bilinmiyorsa en yakın kenarın) güvenli zemine koyar. */
	private static void disariIt(ServerPlayer p, ServerLevel level, Alan alan, Iz iz) {
		Vec3 hedef = disariNokta(p, level, alan, iz.sonDisari);
		if (hedef == null) return; // dışarı bulunamadı (alan dev): bir şey yapma, sonraki tick yine dener
		p.stopRiding();
		Hareket.yerlestir(p, hedef);
		p.setDeltaMovement(Vec3.ZERO);
		p.resetFallDistance();
		p.sendOverlayMessage(Component.translatable("sampiyonlar.vadigiris.itildi").withStyle(ChatFormatting.RED));
		itmeSayisi++;
		iz.icerde = false;
		iz.sonDisari = hedef;
	}

	/**
	 * Maç dışında alanın içinde kalmış oyuncuyu (dönüş kaydı yok; sınır halkası yürüyerek çıkmayı kapatır) alanın en yakın
	 * kenarının dışına koyar ({@code /vadi don}). @return çıkarıldı mı
	 */
	public static boolean disariCikar(ServerPlayer p) {
		ServerLevel level = p.level();
		if (!VADI_ALANI.icinde(level, p.position())) return false;
		Vec3 hedef = disariNokta(p, level, VADI_ALANI, null);
		if (hedef == null) return false;
		p.stopRiding();
		Hareket.yerlestir(p, hedef);
		p.resetFallDistance();
		return true;
	}

	/** En çok bu kadar blok öteye bakılır (alan ≈ 300×300: ortadan kenar ~150). */
	private static final int ARAMA_SINIRI = 640;

	/**
	 * Dışarıdaki güvenli nokta. Önce girdiği yönün tersi (son dışarıdaki konum → şimdiki konum), olmazsa sekiz yönün en yakını.
	 * Kenardan {@code mcVadiItmePayi} blok öte; zemin yüksekliği haritadan, lav üstü atlanır.
	 */
	static Vec3 disariNokta(ServerPlayer p, ServerLevel level, Alan alan, Vec3 sonDisari) {
		Vec3 simdi = p.position();
		if (sonDisari != null && sonDisari.distanceToSqr(simdi) < 64 * 64) {
			Vec3 geri = yatay(sonDisari.subtract(simdi));
			if (geri == null) geri = yatay(p.getLookAngle().reverse());
			if (geri != null) {
				Vec3 n = yondeDisari(level, alan, simdi, geri);
				if (n != null) return n;
			}
		}
		Vec3 enIyi = null;
		for (int i = 0; i < 8; i++) {
			double a = Math.PI / 4 * i;
			Vec3 n = yondeDisari(level, alan, simdi, new Vec3(Math.cos(a), 0, Math.sin(a)));
			if (n != null && (enIyi == null || n.distanceToSqr(simdi) < enIyi.distanceToSqr(simdi))) enIyi = n;
		}
		return enIyi;
	}

	private static Vec3 yatay(Vec3 v) {
		Vec3 y = new Vec3(v.x, 0, v.z);
		return y.lengthSqr() < 1.0E-6 ? null : y.normalize();
	}

	/** {@code yon} boyunca alanın dışına çıkılan ilk yerden pay kadar öte, güvenli zemin; bulunamazsa null. */
	private static Vec3 yondeDisari(ServerLevel level, Alan alan, Vec3 bas, Vec3 yon) {
		int pay = (int) Math.round(LolVeri.mac("mcVadiItmePayi"));
		for (int d = 1; d <= ARAMA_SINIRI; d++) {
			Vec3 n = bas.add(yon.scale(d));
			if (alan.icinde(level, n)) continue;
			// Kenar bulundu: paydan sonra zemine oturt; lav ya da yine alanın içi (yükseklik farkı) ise biraz daha öte
			for (int ek = pay; ek <= pay + 24; ek += 2) {
				Vec3 a = bas.add(yon.scale(d + ek));
				int x = (int) Math.floor(a.x), z = (int) Math.floor(a.z);
				int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
				if (y <= level.getMinY()) continue; // boşluk (End adası kenarı)
				BlockPos zemin = new BlockPos(x, y - 1, z);
				if (level.getFluidState(zemin).is(FluidTags.LAVA) || level.getBlockState(zemin).is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)) continue;
				Vec3 nokta = new Vec3(x + 0.5, y, z + 0.5);
				if (!alan.icinde(level, nokta)) return nokta;
			}
			return null;
		}
		return null;
	}

	// --- Testler -------------------------------------------------------------------------------------------------------

	/** Testler: giriş mesajı beklemesini unutur (sonraki giriş hemen mesaj alır). */
	public static void beklemeyiUnut() {
		for (Iz iz : IZLER.values()) iz.sonMesaj = Integer.MIN_VALUE / 2;
	}

	static {
		// Sıfırlama defteri: maç başı/sonu "izle" önerisi yeniden verilebilir; sunucu duruşunda bütün izler
		MacDurumu.kaydet("VadiGirisi", MacDurumu.NORMAL, b -> izleriYenile(), b -> izleriYenile(), b -> IZLER.clear());
		MacDurumu.kanca("VadiGirisi.test", () -> {
			testAlani = null;
			mesajSayisi = 0;
			sonMesaj = null;
			itmeSayisi = 0;
		});
	}

	private static void izleriYenile() {
		for (Iz iz : IZLER.values()) iz.izleOnerildi = false;
	}
}
