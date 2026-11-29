package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ceviri;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.RunSayfaIslemPayload;
import com.kuzencraft.sampiyonlar.network.RunSayfaSonucPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/**
 * Oyuncunun kayıtlı rün sayfaları (LoL'deki "rün sayfaları" koleksiyonu). Oyuncu en çok
 * {@code lol_degerleri.json → runler.sayfalar.mcSiniri} sayfa saklar; sayfalar kalıcı oyuncu verisindedir
 * ({@link Sampiyonlar#RUN_SAYFALARI}, ölünce / boyut değişince kalır, istemciye yalnız kendisine eşitlenir).
 * <p><b>Etkin sayfa:</b> oyun tarafı ({@link Runler}) bugünkü gibi yalnız {@link Sampiyonlar#RUN_SAYFASI}'nı okur. Etkin
 * sayfa değişince (seç / etkin sayfayı kaydet / sil) {@link Runler#sec} çağrılır: o dize yazılır, rün durumu sıfırlanır,
 * maçta değiştirilemez. Etkin: {@code ""} = şampiyona/role göre öneri (dize yok), {@code "h:<ad>"} = hazır sayfa,
 * {@code "s:<no>"} = oyuncunun sayfası.
 * <p>Eski tek sayfa ({@link Sampiyonlar#RUN_SAYFASI}) ilk girişte "Sayfa 1" olarak içeri alınır (adı boş kalır, istemci
 * kendi dilinde "Sayfa 1" yazar) ve etkin olur. Sunucu her işlemi doğrular (rün kuralları {@link Runler#hata}, ad, sınır);
 * istemciye güvenmez. Hazır sayfalar düzenlenemez, kopyalanır.
 */
public final class RunSayfalari {
	private RunSayfalari() {}

	/** Bir kayıtlı sayfa: kalıcı numara (silinse de başkasına verilmez), ad ("" = "Sayfa no"), sayfa dizesi. */
	public record Kayit(int no, String ad, String dize) {
		public static final Codec<Kayit> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.fieldOf("no").forGetter(Kayit::no),
				Codec.STRING.optionalFieldOf("ad", "").forGetter(Kayit::ad),
				Codec.STRING.fieldOf("dize").forGetter(Kayit::dize)).apply(i, Kayit::new));
		public static final StreamCodec<ByteBuf, Kayit> AG = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Kayit::no, ByteBufCodecs.stringUtf8(64), Kayit::ad, ByteBufCodecs.stringUtf8(256), Kayit::dize, Kayit::new);

		public String hedef() {
			return "s:" + no;
		}
	}

	/** Oyuncunun koleksiyonu. */
	public record Koleksiyon(List<Kayit> sayfalar, String etkin, int sonNo) {
		public static final Koleksiyon BOS = new Koleksiyon(List.of(), "", 0);
		public static final Codec<Koleksiyon> CODEC = RecordCodecBuilder.create(i -> i.group(
				Kayit.CODEC.listOf().optionalFieldOf("sayfalar", List.of()).forGetter(Koleksiyon::sayfalar),
				Codec.STRING.optionalFieldOf("etkin", "").forGetter(Koleksiyon::etkin),
				Codec.INT.optionalFieldOf("sonNo", 0).forGetter(Koleksiyon::sonNo)).apply(i, Koleksiyon::new));
		public static final StreamCodec<ByteBuf, Koleksiyon> AG = StreamCodec.composite(
				Kayit.AG.apply(ByteBufCodecs.list(64)), Koleksiyon::sayfalar, ByteBufCodecs.stringUtf8(96), Koleksiyon::etkin,
				ByteBufCodecs.VAR_INT, Koleksiyon::sonNo, Koleksiyon::new);

		public Kayit bul(String hedef) {
			for (Kayit k : sayfalar) if (k.hedef().equals(hedef)) return k;
			return null;
		}

		/** Etkin hedef; silinmiş bir sayfayı gösteriyorsa "" (öneri). */
		public String etkinHedef() {
			if (etkin.startsWith("s:") && bul(etkin) == null) return "";
			if (etkin.startsWith("h:") && Runler.hazir(etkin.substring(2)) == null) return "";
			return etkin;
		}
	}

	// --- Ayarlar ----------------------------------------------------------------------------------------------

	/** En çok kaç kayıtlı sayfa (json). */
	public static int sinir() {
		JsonObject o = Runler.veri().getAsJsonObject("sayfalar");
		return o != null && o.has("mcSiniri") ? Math.max(1, o.get("mcSiniri").getAsInt()) : 10;
	}

	/** Sayfa adının en çok uzunluğu (karakter; json). */
	public static int adSiniri() {
		JsonObject o = Runler.veri().getAsJsonObject("sayfalar");
		return o != null && o.has("mcAdSiniri") ? Math.max(1, o.get("mcAdSiniri").getAsInt()) : 24;
	}

	// --- Okuma ------------------------------------------------------------------------------------------------

	/** Oyuncunun koleksiyonu (yoksa eski tek sayfadan oluşturulur). */
	public static Koleksiyon koleksiyon(ServerPlayer p) {
		Koleksiyon k = p.getAttached(Sampiyonlar.RUN_SAYFALARI);
		return k != null ? k : gocur(p);
	}

	/**
	 * İlk açılış: eski tek sayfa ({@link Sampiyonlar#RUN_SAYFASI}) varsa "Sayfa 1" olarak içeri alınır ve etkin olur; yoksa boş
	 * koleksiyon (etkin = öneri). Koleksiyonu olan oyuncuya dokunmaz.
	 */
	public static Koleksiyon gocur(ServerPlayer p) {
		Koleksiyon k = p.getAttached(Sampiyonlar.RUN_SAYFALARI);
		if (k != null) return k;
		String eski = p.getAttached(Sampiyonlar.RUN_SAYFASI);
		Runler.Sayfa s = Runler.coz(eski);
		if (s != null) k = new Koleksiyon(List.of(new Kayit(1, "", s.dize())), "s:1", 1);
		else if (eski != null && !eski.isEmpty()) k = new Koleksiyon(List.of(new Kayit(1, "", eski)), "", 1); // bozuk da olsa kaybolmasın
		else k = Koleksiyon.BOS;
		p.setAttached(Sampiyonlar.RUN_SAYFALARI, k);
		return k;
	}

	/** Bir hedefin dizesi ("" = öneri: null). */
	private static String dize(Koleksiyon k, String hedef) {
		if (hedef.startsWith("h:")) return Runler.hazir(hedef.substring(2));
		Kayit r = k.bul(hedef);
		return r == null ? null : r.dize();
	}

	// --- Doğrulama --------------------------------------------------------------------------------------------

	/** Ad kurala uyuyor mu? (boş değil, en çok {@link #adSiniri} karakter, biçim kodu / denetim karakteri yok) @return hata kodu ya da null */
	public static String adHatasi(String ad) {
		if (ad == null || ad.strip().isEmpty()) return Ceviri.kod("sampiyonlar.run_sayfa.hata.ad_bos");
		String t = ad.strip();
		if (t.codePointCount(0, t.length()) > adSiniri()) return Ceviri.kod("sampiyonlar.run_sayfa.hata.ad_uzun", String.valueOf(adSiniri()));
		for (int i = 0; i < t.length(); ) {
			int c = t.codePointAt(i);
			int tur = Character.getType(c);
			if (c == '§' || Character.isISOControl(c) || tur == Character.FORMAT || tur == Character.PRIVATE_USE || tur == Character.SURROGATE
					|| tur == Character.UNASSIGNED || tur == Character.LINE_SEPARATOR || tur == Character.PARAGRAPH_SEPARATOR) {
				return Ceviri.kod("sampiyonlar.run_sayfa.hata.ad_karakter");
			}
			i += Character.charCount(c);
		}
		return null;
	}

	/** Dize geçerli bir sayfa mı? @return {kanonik dize, null} ya da {null, hata kodu} */
	public static String[] dogrula(String dize) {
		String gecersiz = Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
		if (dize == null || dize.isEmpty() || dize.length() > 256) return new String[] {null, gecersiz};
		String[] a = dize.split(",", -1);
		if (a.length != 9) return new String[] {null, gecersiz};
		Runler.Sayfa s = new Runler.Sayfa(a[0], List.of(a[1], a[2], a[3]), List.of(a[4], a[5]), List.of(a[6], a[7], a[8]));
		String h = Runler.hata(s);
		return h != null ? new String[] {null, h} : new String[] {s.dize(), null};
	}

	/** Maç sürerken (oyun aşaması, kadroda) etkin sayfa değişmez ({@link Runler#sec} ile aynı kural). */
	public static boolean etkinKilitli(ServerPlayer p) {
		return com.kuzencraft.sampiyonlar.mac.Mac.asama() == com.kuzencraft.sampiyonlar.mac.Mac.Asama.OYUN
				&& com.kuzencraft.sampiyonlar.mac.Mac.katilimciMi(p);
	}

	// --- İşlemler ---------------------------------------------------------------------------------------------

	public static final String YENI = "yeni", KAYDET = "kaydet", ADLANDIR = "adlandir", KOPYALA = "kopyala", SIL = "sil", SEC = "sec";

	/**
	 * İstemciden gelen işlem. {@code yeni}: ad + dize yeni sayfa (maç dışındaysa etkin olur); {@code kaydet}: hedef sayfanın
	 * adı + dizesi (etkinse oyuna da işler); {@code adlandir}: hedefin adı; {@code kopyala}: hedef (oyuncu ya da hazır sayfa)
	 * ad ile yeni sayfa olur; {@code sil}: hedef silinir (etkinse öneriye dönülür); {@code sec}: hedef etkin olur.
	 * @return hata kodu ({@link Ceviri#kod}) ya da null
	 */
	public static String islem(ServerPlayer p, String islem, String hedef, String ad, String dize) {
		Koleksiyon k = koleksiyon(p);
		hedef = hedef == null ? "" : hedef;
		List<Kayit> l = new ArrayList<>(k.sayfalar());
		String etkin = k.etkinHedef();
		String yok = Ceviri.kod("sampiyonlar.run_sayfa.hata.yok");
		switch (islem == null ? "" : islem) {
			case YENI, KOPYALA -> {
				String h = adHatasi(ad);
				if (h != null) return h;
				if (l.size() >= sinir()) return Ceviri.kod("sampiyonlar.run_sayfa.hata.sinir", String.valueOf(sinir()));
				String kaynak = islem.equals(YENI) ? dize : dize(k, hedef);
				if (kaynak == null) return yok;
				String[] d = dogrula(kaynak);
				if (d[1] != null) return d[1];
				int no = k.sonNo() + 1;
				l.add(new Kayit(no, ad.strip(), d[0]));
				String yeniEtkin = etkin;
				if (islem.equals(YENI) && !etkinKilitli(p) && Runler.sec(p, d[0]) == null) yeniEtkin = "s:" + no;
				p.setAttached(Sampiyonlar.RUN_SAYFALARI, new Koleksiyon(List.copyOf(l), yeniEtkin, no));
				return null;
			}
			case KAYDET, ADLANDIR -> {
				if (hedef.startsWith("h:")) return Ceviri.kod("sampiyonlar.run_sayfa.hata.hazir");
				Kayit r = k.bul(hedef);
				if (r == null) return yok;
				String h = adHatasi(ad);
				if (h != null) return h;
				String yeniDize = r.dize();
				if (islem.equals(KAYDET)) {
					String[] d = dogrula(dize);
					if (d[1] != null) return d[1];
					yeniDize = d[0];
					if (hedef.equals(etkin) && !yeniDize.equals(r.dize())) {
						String sh = Runler.sec(p, yeniDize); // maçta reddeder
						if (sh != null) return sh;
					}
				}
				l.set(l.indexOf(r), new Kayit(r.no(), ad.strip(), yeniDize));
				p.setAttached(Sampiyonlar.RUN_SAYFALARI, new Koleksiyon(List.copyOf(l), k.etkin(), k.sonNo()));
				return null;
			}
			case SIL -> {
				if (hedef.startsWith("h:")) return Ceviri.kod("sampiyonlar.run_sayfa.hata.hazir");
				Kayit r = k.bul(hedef);
				if (r == null) return yok;
				String yeniEtkin = etkin;
				if (hedef.equals(etkin)) {
					String sh = Runler.sec(p, ""); // maçta reddeder; değilse öneriye döner
					if (sh != null) return sh;
					yeniEtkin = "";
				}
				l.remove(r);
				p.setAttached(Sampiyonlar.RUN_SAYFALARI, new Koleksiyon(List.copyOf(l), yeniEtkin, k.sonNo()));
				return null;
			}
			case SEC -> {
				String d = hedef.isEmpty() ? "" : dize(k, hedef);
				if (d == null) return yok;
				String sh = Runler.sec(p, d);
				if (sh != null) return sh;
				p.setAttached(Sampiyonlar.RUN_SAYFALARI, new Koleksiyon(k.sayfalar(), hedef, k.sonNo()));
				return null;
			}
			default -> {
				return Ceviri.kod("sampiyonlar.run_mesaj.gecersiz");
			}
		}
	}

	// --- Ağ -------------------------------------------------------------------------------------------------

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(RunSayfaIslemPayload.TYPE, RunSayfaIslemPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RunSayfaSonucPayload.TYPE, RunSayfaSonucPayload.CODEC);
		com.kuzencraft.sampiyonlar.network.PaketSiniri.al(RunSayfaIslemPayload.TYPE, (pl, p) -> {
			String hata = islem(p, pl.islem(), pl.hedef(), pl.ad(), pl.dize());
			if (ServerPlayNetworking.canSend(p, RunSayfaSonucPayload.TYPE)) {
				ServerPlayNetworking.send(p, new RunSayfaSonucPayload(RunSayfaSonucPayload.SONUC, pl.islem(), hata == null ? "" : hata));
			}
			if (hata == null && pl.islem().equals(SEC)) Runler.bildir(p);
		});
		// Eski tek sayfa ilk girişte içeri alınır (istemci koleksiyonu hemen görsün)
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> server.execute(() -> gocur(handler.getPlayer())));
	}

	/** Koleksiyon ekranını aç (/sampiyon runler). */
	public static void ekranAc(ServerPlayer p) {
		gocur(p);
		if (ServerPlayNetworking.canSend(p, RunSayfaSonucPayload.TYPE)) {
			ServerPlayNetworking.send(p, new RunSayfaSonucPayload(RunSayfaSonucPayload.AC, "", ""));
		} else {
			p.sendSystemMessage(Component.translatable("sampiyonlar.secim_mesaj.istemci_yok"));
		}
	}
}
