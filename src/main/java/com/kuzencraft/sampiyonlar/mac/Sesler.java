package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/**
 * Oyun seslerinin kim tarafından, ne kadar uzaktan duyulduğu (ayarlar {@code data/sampiyonlar/sesler.json}).
 * <ul>
 *   <li><b>Mesafe sınırı</b>: sunucuda çalınan her konumlu ses ({@code ServerLevel.playSeededSound}: yetenekler, vuruşlar,
 *       varlık sesleri) en çok {@link #mesafe()} blok duyulur ({@code mixin/SesMesafeMixin}). Minecraft'ta düzey &gt; 1
 *       sesi yükseltmez, yalnız duyulma mesafesini 16 × düzey yapar; düzey mesafe/16'ya kısılır, ses doğal zayıflayarak
 *       sınırda biter. Yerini bilerek bütün haritaya duyurmak gereken ses için {@link #sinirsiz}. Yalnız maç dünyasında
 *       ({@link #macDunyasi}: Vadi boyutu ya da maç sürerken haritanın dünyası); başka dünyalarda vanilya mesafesi.</li>
 *   <li><b>Sis</b>: sisteki noktanın sesi o takıma gitmez ({@link Sis#sesAlir}, {@code SisSesMixin}).</li>
 *   <li><b>Minyon savaşı</b>: {@link #minyon} kısık çalar; her oyuncuya pencere başına sınırlı sayıda gider.</li>
 *   <li><b>Kişisel</b> (dükkân, altın, totem doldurma, öldürme): {@link #kisisel} yalnız o oyuncuya. Duyurucu ve arayüz
 *       sesleri istemcide ({@code DuyuruHud}, {@code KuleUyari}, {@code PingIstemci}, {@code VurusHissi}) zaten kişisel.</li>
 * </ul>
 */
public final class Sesler {
	private Sesler() {}

	private static JsonObject veri;
	private static double mesafe = -1;
	/** {@link #sinirsiz} sürerken true. */
	private static boolean SINIRSIZ;
	/** {@link #minyon} sürerken true: SisSesMixin oyuncu başına minyon sesi sınırını uygular. */
	private static boolean MINYON;
	/** Oyuncu → [pencere başlangıç tick'i, pencerede giden minyon sesi]. */
	private static final Map<UUID, int[]> MINYON_PENCERE = new HashMap<>();
	private static int sonTemizlik;
	/** Payların ait olduğu sunucu (tek oyunculu dünyadan çıkıp başkasına girince tick sayacı baştan başlar). */
	private static net.minecraft.server.MinecraftServer SUNUCU;

	/** Sınır yüzünden gitmeyen minyon sesi sayısı (testler için). */
	public static int kisilanMinyonSesi;

	/** {@code data/sampiyonlar/sesler.json} (bir kez okunur). */
	public static JsonObject veri() {
		if (veri == null) {
			try (InputStream in = Sesler.class.getResourceAsStream("/data/sampiyonlar/sesler.json")) {
				if (in == null) throw new IllegalStateException("sesler.json bulunamadı");
				veri = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			} catch (java.io.IOException ex) {
				throw new IllegalStateException(ex);
			}
		}
		return veri;
	}

	private static JsonObject minyonVeri() {
		return veri().getAsJsonObject("minyon");
	}

	/** Konumlu seslerin en çok duyulduğu mesafe (blok). */
	public static double mesafe() {
		if (mesafe < 0) mesafe = veri().get("mesafe").getAsDouble();
		return mesafe;
	}

	// --- Mesafe sınırı (SesMesafeMixin) -----------------------------------------------------------------------

	/**
	 * Mesafe sınırının geçerli olduğu dünya mı: Vadi boyutu (modun kendi dünyası) ya da maç sürerken haritanın bulunduğu
	 * dünya (harita elle ana dünyaya işaretlendiyse orası). Başka dünyalarda vanilya sesleri (ghast 80 blok, Warden, çan,
	 * keçi borusu, başka modların uzak sesleri) kısılmaz (Ar-Ge 9 U3). Gerçek dünyaya yerleştirilmiş Vadi'nin dünyası (Ar-Ge 13)
	 * yalnız maç sürerken (o zaman maçın seviyesi odur).
	 */
	public static boolean macDunyasi(ServerLevel level) {
		if (com.kuzencraft.sampiyonlar.mac.yerlesim.VadiAlani.ayriBoyut(level)) return true;
		return Mac.asama() != Mac.Asama.BEKLEME && level == VadiNoktalari.seviye(level.getServer());
	}

	/** Çalınacak sesin düzeyi: maç dünyasında duyulma mesafesi {@link #mesafe()}'yi aşmasın diye en çok mesafe/16. */
	public static float duzey(ServerLevel level, float duzey) {
		if (SINIRSIZ || !macDunyasi(level)) return duzey;
		return Math.min(duzey, (float) (mesafe() / 16.0));
	}

	/** Sunucunun sesi gönderdiği yarıçap (sabit menzilli sesler dahil): maç dünyasında en çok {@link #mesafe()}. */
	public static double menzil(ServerLevel level, double menzil) {
		return SINIRSIZ || !macDunyasi(level) ? menzil : Math.min(menzil, mesafe());
	}

	/** İçinde çalınan sesler mesafe sınırına tabi değil (vanilla mesafesi; sis kuralı yine işler). Sunucu iş parçacığında. */
	public static void sinirsiz(Runnable r) {
		boolean once = SINIRSIZ;
		SINIRSIZ = true;
		try {
			r.run();
		} finally {
			SINIRSIZ = once;
		}
	}

	// --- Kişisel sesler -----------------------------------------------------------------------------------------

	/** Yalnız bu oyuncunun duyduğu, konumunda çalan ses (dükkân, altın, totem doldurma...). */
	public static void kisisel(ServerPlayer p, Holder<SoundEvent> ses, SoundSource kaynak, float duzey, float perde) {
		if (p.connection == null) return;
		p.connection.send(new ClientboundSoundPacket(ses, kaynak, p.getX(), p.getY(), p.getZ(), duzey, perde, p.getRandom().nextLong()));
	}

	public static void kisisel(ServerPlayer p, SoundEvent ses, SoundSource kaynak, float duzey, float perde) {
		kisisel(p, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ses), kaynak, duzey, perde);
	}

	/** Yalnız bu oyuncunun duyduğu arayüz sesi ({@link ModSesleri}; "Arayüz" ses kaydırıcısıyla kısılır). */
	public static void arayuz(ServerPlayer p, SoundEvent ses, float duzey, float perde) {
		kisisel(p, ses, SoundSource.UI, duzey, perde);
	}

	// --- Minyon sesleri ----------------------------------------------------------------------------------------

	/** json'daki minyon sesinin ("vurus", "atis", "aci", "olum") düzeyi. */
	public static float minyonDuzeyi(String tur) {
		return minyonVeri().getAsJsonObject("sesler").getAsJsonObject(tur).get("duzey").getAsFloat();
	}

	/** json'daki minyon sesinin perdesi; json'da yoksa verilen (varlığın ses perdesi). */
	public static float minyonPerdesi(String tur, float varsayilan) {
		JsonObject o = minyonVeri().getAsJsonObject("sesler").getAsJsonObject(tur);
		return o.has("perde") ? o.get("perde").getAsFloat() : varsayilan;
	}

	/** Minyonlar yürürken adım sesi çıkarır mı? */
	public static boolean minyonAdimi() {
		return minyonVeri().get("adim").getAsBoolean();
	}

	/** Bir oyuncunun saniyede duyabileceği en çok minyon sesi. */
	public static double minyonSaniyedeAzami() {
		JsonObject m = minyonVeri();
		return m.get("pencereBasinaAzami").getAsDouble() * 20.0 / m.get("pencereTick").getAsDouble();
	}

	/** Minyon savaşı sesi (json "minyon.sesler"): kısık, oyuncu başına sınırlı ({@link #oyuncuyaIzin}). */
	public static void minyon(ServerLevel level, Entity minyon, SoundEvent ses, String tur, float perde) {
		boolean once = MINYON;
		MINYON = true;
		try {
			level.playSound(null, minyon.getX(), minyon.getY(), minyon.getZ(), ses, minyon.getSoundSource(), minyonDuzeyi(tur),
					minyonPerdesi(tur, perde));
		} finally {
			MINYON = once;
		}
	}

	/**
	 * {@code SisSesMixin}: çalan ses bu oyuncuya gitsin mi (sis kuralından sonra)? Minyon sesi değilse evet; minyon sesiyse
	 * oyuncunun bu penceredeki payı dolmadıysa.
	 */
	public static boolean oyuncuyaIzin(ServerPlayer p) {
		if (!MINYON) return true;
		net.minecraft.server.MinecraftServer sv = p.level().getServer();
		if (sv != SUNUCU) {
			MINYON_PENCERE.clear();
			SUNUCU = sv;
			sonTemizlik = sv.getTickCount();
		}
		int simdi = sv.getTickCount();
		JsonObject m = minyonVeri();
		int pencere = m.get("pencereTick").getAsInt(), azami = m.get("pencereBasinaAzami").getAsInt();
		// Yeni dünya/sunucu açılınca tick sayısı baştan başlar: geriye giden sayaçlar sıfırlanır (yoksa minyon sesleri kesilir)
		if (simdi - sonTemizlik > 20 * 60 || simdi < sonTemizlik) {
			MINYON_PENCERE.values().removeIf(d -> simdi - d[0] > pencere || simdi < d[0]);
			sonTemizlik = simdi;
		}
		int[] d = MINYON_PENCERE.computeIfAbsent(p.getUUID(), k -> new int[] {simdi, 0});
		if (simdi - d[0] >= pencere || simdi < d[0]) {
			d[0] = simdi;
			d[1] = 0;
		}
		if (d[1] >= azami) {
			kisilanMinyonSesi++;
			return false;
		}
		d[1]++;
		return true;
	}

	static { MacDurumu.sunucuDurunca("Sesler", () -> { MINYON_PENCERE.clear(); SUNUCU = null; }); MacDurumu.kanca("Sesler.kisilanMinyonSesi", () -> kisilanMinyonSesi = 0); } // sıfırlama defteri
}
