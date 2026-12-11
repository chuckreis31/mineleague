package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

/**
 * Maç izleyicileri (LoL'deki maç izleme). Maç kuruluyken (seçim, oyun, maç sonu bekleyişi) kadroda olmayan oyuncu
 * ({@link Mac#katilimciMi} değil; botlar kadrodadır) maça <b>karışamaz</b>, yalnız izleyebilir:
 * <ul>
 *   <li><b>Karışma kapısı</b> ({@link #karisamaz}): kadro dışı oyuncu ile maçın birimleri (kadro, bot, minyon, yapı,
 *       canavar, totem, bitki...) arasında hasar, kitle kontrol, itme/çekme, iyileştirme/kalkan, işaret, hedef alma yoktur.
 *       Kural tek yerde; ortak geçitler buraya sorar: {@code Hasar.ver/birimden}, {@code LivingEntityHasarMixin}
 *       (vanilya hasar, iksir etkisi, iyileşme), {@code KitleKontrol.bagisikMi/dusmanMi/dostMu/yak}, {@code Destek},
 *       {@code Hedefleme.nisangahtaki}, {@code OtomatikSaldiri.hedefOlabilir}, {@code Lanet}, {@code OlumIsareti},
 *       {@code Alay}, {@code StatMotoru.tpVer}. Kaynağı parametre olmayan geçitler (kitle kontrol, kalkan, iyileştirme)
 *       o an çalışan yeteneğin sahibine bakar ({@link Destek#verici}, {@link com.kuzencraft.sampiyonlar.champion.Baglam}).</li>
 *   <li><b>İzleyici hâli</b> ({@link #izleyiciMi}): maçın Vadi boyutundaki kadro dışı oyuncu vanilya izleyici moduna
 *       alınır; yetenek, normal vuruş, büyü, eşya tuşları işlemez. Op + yaratıcı moddaki hakem yaratıcıda kalabilir (harita
 *       düzeltme); kapı ona da işler. Eski oyun modu {@link Mac#ONCEKI_MOD}'a (kalıcı: sunucu çökerse girişte geri gelir),
 *       geldiği yer {@link VadiBoyutu#DONUS}'a yazılır; maç bitince/iptal edilince ya da Vadi'den çıkınca geri verilir.</li>
 *   <li>{@code /vadi izle} ({@link #izlet}): maç kuruluyken oyuncuyu Vadi'ye izleyici olarak götürür. Maç başlarken
 *       takımsız çevrimiçi oyunculara tıklanabilir "Maçı izle" satırı gider.</li>
 * </ul>
 * Maç yokken (BEKLEME, kum havuzu, antrenman kuklası) hiçbir kural işlemez. Harita ana dünyadaysa (eski kurulum) oradaki
 * oyuncular izleyici moduna zorlanmaz (hayatta kalma oynayanlar etkilenmesin); karışma kapısı yine işler.
 */
public final class Izleyiciler {
	private Izleyiciler() {}

	/** Bu maçta izleyici moduna aldığımız oyuncular (maç sonu / Vadi'den çıkışta geri verilir). */
	private static final Set<UUID> IZLEYICI = new HashSet<>();
	/** Lobide İzleyiciler bölümünde kalanlar ({@link #oyunBaslayincaIzlet}): oyun başlayınca davet yerine doğrudan izlemeye alınır. */
	private static final Set<UUID> OTOMATIK = new HashSet<>();
	/** Testler için: gönderilen "Maçı izle" davet satırı sayısı. */
	public static int davetSayisi;

	/** Mac.init çağırır. */
	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(Izleyiciler::tick);
		IzleyiciYayini.init(); // tam görüşlü izleyiciye 5v5 şerit, görüş seçimi, kamera (Ar-Ge 23 A15)
	}

	// --- Yüklemler -----------------------------------------------------------------------------------------------------

	/** Maç kurulu mu (seçim, oyun ya da maç sonu bekleyişi)? */
	public static boolean macKurulu() {
		return Mac.asama() != Mac.Asama.BEKLEME;
	}

	/** Kadro dışı: maç kuruluyken bu maçın kadrosunda olmayan oyuncu (nerede olursa olsun). */
	public static boolean kadroDisi(ServerPlayer p) {
		return macKurulu() && !kadroda(p);
	}

	/**
	 * Kadroda mı: {@link Mac#katilimciMi}; ya da maç kaydı olan sahte oyuncu. Fabric {@code FakePlayer}'ın takımı her zaman
	 * null olduğundan ({@code getTeam} ezilmiş) katılımcı sayılamaz; oyunda bot olmayan sahte oyuncunun kaydı olmaz, yalnız
	 * testler sahte rakibi {@code Mac.testSatiri} ile kadroya yazar.
	 */
	private static boolean kadroda(ServerPlayer p) {
		return Mac.katilimciMi(p) || p instanceof FakePlayer && Mac.istatistik(p) != null;
	}

	/**
	 * İzleyici: kadro dışı ve maçın alanında ({@link VadiAlani#macAlaninda}: Vadi boyutu, yerleştirilmiş Vadi'nin kutusu ya da
	 * eski haritanın dünyası). Yetenek/eşya/büyü/normal vuruş tuşları işlemez.
	 */
	public static boolean izleyiciMi(ServerPlayer p) {
		return kadroDisi(p) && VadiAlani.macAlaninda(p);
	}

	/**
	 * Karışma kapısı: {@code a} ile {@code b} arasında hiçbir etki (hasar, kitle kontrol, itme, iyileştirme, kalkan, işaret,
	 * hedef alma) olmamalı mı? Maç kuruluyken biri kadro dışı oyuncu, öbürü maçın birimiyse evet. Mermi, evcil hayvan ve
	 * yoldaş sahibinin yerine geçer. Kendine etki ve maç yokken her şey serbest.
	 */
	public static boolean karisamaz(Entity a, Entity b) {
		if (a == null || b == null || !macKurulu()) return false;
		Entity sa = sahip(a), sb = sahip(b);
		if (sa == sb) return false;
		return disarida(sa) && macBirimi(sb) || disarida(sb) && macBirimi(sa);
	}

	/** O an çalışan yeteneğin sahibi ({@link Destek#verici}) bu hedefe etki edemez mi? (kaynağı parametre olmayan geçitler) */
	public static boolean baglamEngeller(Entity hedef) {
		return karisamaz(Destek.verici, hedef);
	}

	private static boolean disarida(Entity e) {
		return e instanceof ServerPlayer p && !kadroda(p);
	}

	/** Maçın birimi: kadrodaki oyuncu/bot; oyuncu olmayan varlıklardan maçın dünyasındakiler (antrenman kuklası hariç). */
	private static boolean macBirimi(Entity e) {
		if (e instanceof Player) return e instanceof ServerPlayer p && kadroda(p);
		if (e instanceof Kukla) return false;
		MinecraftServer sv = e.level().getServer();
		ServerLevel vadi = sv == null ? null : VadiNoktalari.seviye(sv);
		if (vadi == null || e.level() != vadi) return false;
		// Harita ana dünyadaysa (eski kurulum) o dünyanın sıradan canlıları (zombi, inek...) maçın birimi değildir: hayatta kalma
		// oynayan kadro dışı oyuncu onlarla eskisi gibi dövüşür; yalnız modun kendi varlıkları (minyon, yapı, canavar, totem...)
		return ayriBoyut(vadi) || e.getClass().getName().startsWith("com.kuzencraft.sampiyonlar.");
	}

	/** Mermi / evcil hayvan / yoldaş → sahibi (zincir en çok 4 adım); sahipsizse kendisi. */
	static Entity sahip(Entity e) {
		for (int i = 0; i < 4 && e != null && !(e instanceof Player); i++) {
			Entity s = e instanceof Yoldas y ? y.sahip() : e instanceof TraceableEntity t ? t.getOwner()
					: e instanceof OwnableEntity o ? o.getOwner() : null;
			if (s == null) return e;
			e = s;
		}
		return e;
	}

	/** Hakem: op ve yaratıcı modda (harita düzeltir; izleyici moduna zorlanmaz, ama karışma kapısı ona da işler). */
	public static boolean hakem(ServerPlayer p) {
		return p.isCreative() && p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
	}

	/** Maçın dünyası ayrı Vadi boyutu mu? (izleyici moduna zorlama yalnız orada) */
	private static boolean ayriBoyut(ServerLevel vadi) {
		return VadiAlani.ayriBoyut(vadi);
	}

	// --- İzleyici hâli -------------------------------------------------------------------------------------------------

	private static void tick(MinecraftServer server) {
		if (server.getTickCount() % 5 != 2 || !macKurulu() && IZLEYICI.isEmpty()) return;
		ServerLevel vadi = VadiNoktalari.seviye(server);
		// Vadi boyutunda kadro dışı herkes izleyici moduna alınır; yerleştirilmiş Vadi'de (aynı dünyada hayatta kalma oynayanlar
		// var) yalnız izlemeye gelen (/vadi izle) alanda kaldıkça izleyici, alandan çıkınca bırakılır
		boolean zorla = macKurulu() && VadiAlani.dunyasi(vadi);
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer) continue; // istemcisi yok (botlar zaten kadroda)
			boolean olmali = zorla && p.level() == vadi && VadiAlani.icinde(p) && !Mac.katilimciMi(p)
					&& (ayriBoyut(vadi) || IZLEYICI.contains(p.getUUID()));
			if (olmali && hakem(p)) {
				// Op kendini yaratıcıya aldı: hakem; kendi seçimi, maç sonunda modu geri yazılmaz
				if (IZLEYICI.remove(p.getUUID())) p.removeAttached(Mac.ONCEKI_MOD);
			} else if (olmali) {
				izleyiciYap(p);
			} else if (IZLEYICI.contains(p.getUUID())) {
				birak(p); // Vadi'den çıktı (/vadi don) ya da maç bitti
			}
		}
	}

	/** Oyuncuyu izleyici moduna alır (eski modu kalıcı olarak saklanır). Hakem dokunulmaz. */
	private static void izleyiciYap(ServerPlayer p) {
		if (hakem(p)) return;
		boolean yeni = IZLEYICI.add(p.getUUID());
		if (p.gameMode() == GameType.SPECTATOR) return; // zaten izleyici (kendi seçimi): geri yazılacak mod yok
		if (!p.hasAttached(Mac.ONCEKI_MOD)) p.setAttached(Mac.ONCEKI_MOD, p.gameMode()); // sunucu çökerse girişte geri gelir
		p.setGameMode(GameType.SPECTATOR);
		p.setCamera(p);
		if (yeni) p.sendSystemMessage(Component.translatable("sampiyonlar.izleyici.oldun").withStyle(ChatFormatting.GRAY));
	}

	/**
	 * İzleyici hâlini bitirir: dönüş kaydı varsa geldiği yere ve o oyun moduna döner, yoksa yalnız eski oyun modu geri gelir.
	 * Eski mod hiçbir zaman izleyiciyken varılan bir yerde verilmez: izleyici modunun "oyuncuya ışınlan"ı boyut dışına kapalı
	 * ({@code IzleyiciIsinlanmaMixin}); Vadi'den başka yoldan (op /tp) çıkan da kaydı varsa oraya döner.
	 */
	private static void birak(ServerPlayer p) {
		IZLEYICI.remove(p.getUUID());
		boolean dondu = VadiBoyutu.don(p); // yer ve mod (kayıt /vadi don'da silinmişse false)
		GameType eski = p.getAttached(Mac.ONCEKI_MOD);
		if (eski == null) return;
		p.removeAttached(Mac.ONCEKI_MOD);
		if (!dondu) p.setGameMode(eski == GameType.SPECTATOR ? GameType.SURVIVAL : eski);
	}

	/** Maç bitti / iptal: izleyiciler eski modlarına ve (Vadi boyutundaysa) geldikleri yere döner. */
	private static void macSonu(MinecraftServer server) {
		for (UUID u : Set.copyOf(IZLEYICI)) {
			ServerPlayer p = server.getPlayerList().getPlayer(u);
			if (p != null && !Mac.katilimciMi(p)) birak(p);
			// çevrimdışı: ONCEKI_MOD ve DONUS kalıcı; girişte YenidenBaglanma / VadiBoyutu geri verir
		}
		IZLEYICI.clear();
	}

	/**
	 * Lobi ekranından başlatılan maç: lobide İzleyiciler bölümünde kalan oyuncular oyun başlayınca (seçim bitince) komut yazmadan
	 * izlemeye alınır. Maç seçimde iptal edilirse liste silinir.
	 */
	public static void oyunBaslayincaIzlet(java.util.Collection<UUID> oyuncular) {
		OTOMATIK.clear();
		OTOMATIK.addAll(oyuncular);
	}

	/** Oyun başladı: lobi izleyicileri izlemeye alınır; diğer takımsız çevrimiçi oyunculara tıklanabilir "Maçı izle" satırı. */
	private static void davetEt(MinecraftServer server) {
		ServerLevel vadi = VadiNoktalari.seviye(server);
		Set<UUID> otomatik = Set.copyOf(OTOMATIK);
		OTOMATIK.clear();
		if (!VadiAlani.dunyasi(vadi)) return;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p instanceof FakePlayer || Mac.katilimciMi(p) || p.level() == vadi && VadiAlani.icinde(p)) continue;
			if (otomatik.contains(p.getUUID()) && izlet(p) == null) {
				p.sendSystemMessage(Component.translatable("sampiyonlar.izleyici.izliyorsun").withStyle(ChatFormatting.GRAY));
				continue;
			}
			// Tıklanır komut oyuncunun dilinde (istemcinin komut ağacında yalnız kendi dilinin adı var: KomutDili)
			String komut = "/" + com.kuzencraft.sampiyonlar.KomutDili.yol(com.kuzencraft.sampiyonlar.KomutDili.dil(p), "vadi izle");
			davetSayisi++;
			p.sendSystemMessage(Component.translatable("sampiyonlar.izleyici.davet").withStyle(ChatFormatting.GOLD).append(" ")
					.append(Component.translatable("sampiyonlar.izleyici.izle_dugme").withStyle(s -> s.withColor(ChatFormatting.AQUA)
							.withUnderlined(true)
							.withClickEvent(new ClickEvent.RunCommand(komut))
							.withHoverEvent(new HoverEvent.ShowText(Component.translatable("sampiyonlar.izleyici.izle_ipucu"))))));
		}
	}

	/**
	 * Lobi ve {@code /vadi izle} giriş noktası: oyuncuyu maçı izlemeye götürür (Vadi'nin ortasına, izleyici modunda); geldiği
	 * yer ve oyun modu {@code /vadi don} ve maç sonu için saklanır.
	 * @return hata kodu ({@link Ceviri#kod}; gösteren {@link Ceviri#coz}) ya da null
	 */
	public static String izlet(ServerPlayer p) {
		MinecraftServer server = p.level().getServer();
		if (!macKurulu()) return Ceviri.kod("sampiyonlar.izleyici.mac_yok");
		if (Mac.katilimciMi(p)) return Ceviri.kod("sampiyonlar.izleyici.kadroda");
		VadiNoktalari n = VadiNoktalari.get(server);
		ServerLevel vadi = VadiNoktalari.seviye(server);
		if (!n.hazir()) return Ceviri.kod("sampiyonlar.vadi.harita_yok");
		if (!VadiAlani.dunyasi(vadi)) return Ceviri.kod("sampiyonlar.izleyici.boyut_yok");
		VadiBoyutu.girisKaydet(p, vadi); // dönüş yeri ve oyun modu (Vadi dışındaysa)
		VadiNoktalari.Us mavi = n.us(com.kuzencraft.sampiyonlar.champion.Takimlar.MAVI);
		VadiNoktalari.Us kirmizi = n.us(com.kuzencraft.sampiyonlar.champion.Takimlar.KIRMIZI);
		double x = (mavi.x + kirmizi.x) / 2, z = (mavi.z + kirmizi.z) / 2;
		double y = VadiNoktalari.guvenliY(vadi, x, Math.min(mavi.y, kirmizi.y), z) + 24;
		float yaw = (float) Math.toDegrees(Math.atan2(-(kirmizi.x - mavi.x), kirmizi.z - mavi.z)); // kırmızı üsse bakar
		izleyiciYap(p); // ışınlanmadan önce: hayatta kalma modunda havada belirmesin
		p.teleportTo(vadi, x, y, z, Set.of(), yaw, 50, true);
		p.resetFallDistance();
		return null;
	}

	static {
		MacDurumu.kaydet("Izleyiciler", MacDurumu.NORMAL, b -> davetEt(b.server()), b -> {
			OTOMATIK.clear();
			macSonu(b.server());
		}, b -> {
			OTOMATIK.clear();
			IZLEYICI.clear();
		});
		MacDurumu.kanca("Izleyiciler.davetSayisi", () -> davetSayisi = 0);
	} // sıfırlama defteri
}
