package com.kuzencraft.sampiyonlar.mac.kalkan;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Vadi kalkanı §1: eşya kasası. Kalkana girişte oyuncunun bütün eşyaları kasaya ({@link Kalkan#KASA}, oyuncu verisine
 * yazılan ek): imleçteki eşya, envanter zanaat ızgarası, ana envanter + zırh + ikinci el ({@link Inventory} 0..42), açık
 * kabın geçici yuvaları (kapatılınca envantere dönenler) ve ek yuva modları ({@link EkYuvalar}). Maç dükkânı gerçek eşya
 * kullanmaz (eşyalar maç istatistiğinde, {@code Dukkan}); kasa onu bozmaz.
 * <p><b>Geri verme</b> (maç sonu, iptal, sunucu duruşu, maç yokken giriş): her eşya kendi yuvasına (boşsa), olmazsa envantere
 * eklenir; sığmayan yere atılmaz, oyuncunun "taşan" listesine ({@link Kalkan#TASAN}) yazılır, {@code /vadi kasa} ile alınır.
 * Maç sırasında envantere giren eşya (komut, başka mod) silinmez: kasadakiler onun yanına döner.
 * <p>Kalkan altındaki oyuncu dünyadan eşya toplayamaz ({@code mixin/KalkanToplamaMixin}).
 */
public final class EsyaKasasi {
	private EsyaKasasi() {}

	/**
	 * Kasadaki bir eşya ve geldiği yer: {@code e:<i>} envanter yuvası, {@code x:<kaynak/anahtar>:<i>} ek yuva, {@code i}
	 * imleç, {@code z:<i>} zanaat ızgarası, {@code b} sonradan eklenen (yeniden bağlanma, açık kap): bu üçü envantere eklenir.
	 */
	public record Yuva(String yer, ItemStack esya) {
		public static final Codec<Yuva> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("yer").forGetter(Yuva::yer),
				ItemStack.CODEC.fieldOf("esya").forGetter(Yuva::esya)).apply(i, Yuva::new));
	}

	/**
	 * Hoşgörülü liste: okunamayan öğe (sunucudan kaldırılmış modun eşyası) bütün listeyi düşürmesin, atlanıp konsola yazılsın.
	 */
	static <T> Codec<List<T>> esnekListe(Codec<T> oge) {
		Codec<List<T>> siki = oge.listOf();
		return new Codec<>() {
			@Override
			public <D> DataResult<D> encode(List<T> girdi, DynamicOps<D> ops, D onEk) {
				return siki.encode(girdi, ops, onEk);
			}

			@Override
			public <D> DataResult<Pair<List<T>, D>> decode(DynamicOps<D> ops, D girdi) {
				return ops.getStream(girdi).map(akis -> {
					List<T> l = new ArrayList<>();
					akis.forEach(e -> oge.parse(ops, e).resultOrPartial(h -> Sampiyonlar.LOGGER.error("Vadi kalkanı: kasadaki bir kayıt okunamadı: {}", h))
							.ifPresent(l::add));
					return Pair.of(l, ops.empty());
				});
			}
		};
	}

	/** Kalkan altındaki oyuncu yerden eşya alamaz. */
	public static boolean toplayamaz(ServerPlayer p) {
		return KalkanAyarlari.esyaKasasi() && Kalkan.kalkanda(p);
	}

	/** Kasaya alınacak bir yuva: içindeki eşya, boşaltma işi ve "hâlâ dolu mu" sorusu (boşaltma hata atarsa). */
	private record Aday(String yer, ItemStack esya, Runnable bosalt, BooleanSupplier dolu) {}

	/**
	 * Oyuncunun eşyalarını kasaya alır (yuvalar boşalır). Atomik (Ar-Ge 15 F1): her grup önce kopyalanıp kasaya <b>yazılır</b>
	 * ({@link Kalkan.Kayit#yaz}), sonra boşaltılır; boşaltılamayan (hata atan, yerinde kalan) yuva kasadan geri çıkar.
	 * Arada hata atılırsa (başka mod) her eşya ya kasada ya yerindedir, ikisinde birden ya da hiçbirinde değil.
	 * @param sonradan yeniden bağlanma: envanterde bulunan (girişte eklenen) eşyalar {@code b} olarak
	 */
	static void topla(ServerPlayer p, boolean sonradan, Kalkan.Kayit kayit, Kalkan.Rapor rapor) {
		// 1. İmleç (açık menünün taşıdığı)
		AbstractContainerMenu menu = p.containerMenu;
		ItemStack imlec = menu.getCarried();
		if (!imlec.isEmpty()) {
			al(p, kayit, rapor, null, List.of(new Aday("i", imlec, () -> menu.setCarried(ItemStack.EMPTY), () -> !menu.getCarried().isEmpty())));
		}
		// 2. Envanterin 2×2 zanaat ızgarası
		CraftingContainer z = p.inventoryMenu.getCraftSlots();
		List<Aday> izgara = new ArrayList<>();
		for (int i = 0; i < z.getContainerSize(); i++) {
			int yuva = i;
			ItemStack s = z.getItem(i);
			if (!s.isEmpty()) izgara.add(new Aday("z:" + i, s, () -> z.removeItemNoUpdate(yuva), () -> !z.getItem(yuva).isEmpty()));
		}
		if (al(p, kayit, rapor, null, izgara) > 0) p.inventoryMenu.slotsChanged(z);
		// 3. Ana envanter, zırh, ikinci el (gövde/eyer yuvaları da: oyuncuda boş)
		al(p, kayit, rapor, null, envanter(p, sonradan ? "b" : null));
		KalkanHatasi.testNoktasi("esya-orta"); // test: sunucunun burada düşmesi (envanter kasada, ek yuvalar yerinde)
		// 4. Açık kap: geçici yuvaları (zanaat masası ızgarası...) kapanınca artık boş envantere döner, onlar da alınır
		if (p.containerMenu != p.inventoryMenu) {
			KalkanHatasi.calistir(p, "eşya kasası: açık kabı kapatma", p::closeContainer);
			al(p, kayit, rapor, null, envanter(p, "b"));
		}
		// 5. Ek yuva modları: kap başına; okunamayan kap atlanır (eşyaları yerinde kalır)
		for (Map.Entry<String, EkYuvalar.Kap> en : EkYuvalar.hepsi(p).entrySet()) {
			EkYuvalar.Kap kap = en.getValue();
			String kaynak = EkYuvalar.kaynakAdi(en.getKey());
			List<Aday> l = new ArrayList<>();
			try {
				for (int i = 0; i < kap.boyut(); i++) {
					int yuva = i;
					ItemStack s = kap.al(i);
					if (!s.isEmpty()) l.add(new Aday("x:" + en.getKey() + ":" + i, s, () -> kap.koy(yuva, ItemStack.EMPTY), () -> !kap.al(yuva).isEmpty()));
				}
			} catch (RuntimeException | LinkageError e) {
				KalkanHatasi.bildir(p, "eşya kasası: ek yuva okuma", kaynak, e);
				continue;
			}
			if (al(p, kayit, rapor, kaynak, l) > 0) rapor.adAlani(kaynak);
		}
		p.inventoryMenu.broadcastChanges();
	}

	/**
	 * Bir grup yuvayı kasaya alır: önce kopyalar kasaya yazılır, sonra yuvalar boşaltılır; boşaltma hata atar ve eşya yerinde
	 * kalırsa kasadan geri çıkar (yerinde mi bilinemezse kasada kalır: kayıp olmasın). @return kasaya alınan yuva sayısı
	 * @param kaynak hata logu için mod adı (ek yuva), bilinmiyorsa null
	 */
	private static int al(ServerPlayer p, Kalkan.Kayit kayit, Kalkan.Rapor rapor, String kaynak, List<Aday> adaylar) {
		if (adaylar.isEmpty()) return 0;
		List<Yuva> yuvalar = new ArrayList<>();
		for (Aday a : adaylar) {
			Yuva y = new Yuva(a.yer(), a.esya().copy());
			yuvalar.add(y);
			kayit.esyalar.add(y);
		}
		kayit.yaz(); // önce kayıt
		int alinan = 0;
		boolean geriCikti = false;
		for (int i = 0; i < adaylar.size(); i++) {
			Aday a = adaylar.get(i);
			try {
				a.bosalt().run();
				alinan++;
				continue;
			} catch (RuntimeException | LinkageError e) {
				KalkanHatasi.bildir(p, "eşya kasası: yuva boşaltma", kaynak, e);
			}
			boolean dolu;
			try {
				dolu = a.dolu().getAsBoolean();
			} catch (RuntimeException | LinkageError e) {
				dolu = false; // bilinmiyor: kasada kalsın (en kötü ihtimalle iki kopya, asla kayıp değil)
			}
			if (dolu) {
				kayit.esyalar.remove(yuvalar.get(i));
				geriCikti = true;
			} else alinan++;
		}
		if (geriCikti) kayit.yaz();
		rapor.esya += alinan;
		return alinan;
	}

	private static List<Aday> envanter(ServerPlayer p, String yer) {
		Inventory inv = p.getInventory();
		List<Aday> l = new ArrayList<>();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			int yuva = i;
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty()) l.add(new Aday(yer != null ? yer : "e:" + i, s, () -> inv.setItem(yuva, ItemStack.EMPTY), () -> !inv.getItem(yuva).isEmpty()));
		}
		return l;
	}

	/**
	 * Kasayı geri verir: her eşya kendi yuvasına (boşsa), olmazsa envantere, sığmayan taşan listesine ({@link Kalkan#TASAN}).
	 * Atomik (Ar-Ge 15 F1): eşya kasadan ancak bir yere konduktan sonra silinir ve kasa hemen yazılır; hata atan ek yuva
	 * eşyayı envantere bırakır. Çağıran ({@link Kalkan#cik}) kasada kalanı (beklenmedik hata) taşan listesine taşır.
	 */
	static void geriVer(ServerPlayer p, Kalkan.Kayit kayit) {
		Inventory inv = p.getInventory();
		Map<String, EkYuvalar.Kap> ek = null;
		// 1. Kendi yuvasına dönenler
		for (Yuva y : List.copyOf(kayit.esyalar)) {
			if (y.esya().isEmpty()) {
				kayit.esyalar.remove(y);
				continue;
			}
			String yer = y.yer();
			boolean kondu = false;
			if (yer.startsWith("e:")) {
				int i = sayi(yer.substring(2));
				if (i >= 0 && i < inv.getContainerSize() && inv.getItem(i).isEmpty()) {
					inv.setItem(i, y.esya().copy());
					kondu = true;
				}
			} else if (yer.startsWith("x:")) {
				if (ek == null) ek = EkYuvalar.hepsi(p);
				kondu = ekYuvayaKoy(p, ek, yer, y.esya().copy());
			}
			if (kondu) {
				kayit.esyalar.remove(y);
				kayit.yaz();
			}
		}
		// 2. Kalanlar envantere; sığmayan taşan listesine
		for (Yuva y : List.copyOf(kayit.esyalar)) {
			ItemStack s = y.esya().copy();
			try {
				inv.add(s); // sığanı s'den düşer
			} catch (RuntimeException | LinkageError e) {
				KalkanHatasi.bildir(p, "çıkış: envantere ekleme", null, e);
			}
			if (!s.isEmpty()) kayit.tasanaEkle(s);
			kayit.esyalar.remove(y);
			kayit.yaz();
		}
		p.inventoryMenu.broadcastChanges();
	}

	/** Ek yuvaya geri koyar. Hata atarsa eşya yuvaya yazılmış mı bakılır: yazıldıysa konmuş sayılır (iki kopya olmasın). */
	private static boolean ekYuvayaKoy(ServerPlayer p, Map<String, EkYuvalar.Kap> ek, String yer, ItemStack s) {
		int ayrac = yer.lastIndexOf(':');
		if (ayrac <= 2) return false;
		String anahtar = yer.substring(2, ayrac);
		EkYuvalar.Kap kap = ek.get(anahtar);
		int i = sayi(yer.substring(ayrac + 1));
		if (kap == null || i < 0) return false;
		try {
			if (i >= kap.boyut() || !kap.al(i).isEmpty()) return false;
			kap.koy(i, s);
			return true;
		} catch (RuntimeException | LinkageError e) {
			KalkanHatasi.bildir(p, "çıkış: ek yuvaya geri koyma", EkYuvalar.kaynakAdi(anahtar), e);
		}
		try {
			return ItemStack.matches(kap.al(i), s);
		} catch (RuntimeException | LinkageError e) {
			return false; // bilinmiyor: envantere (kayıp yok)
		}
	}

	/** Taşan listesinden envantere sığanları verir. @return hâlâ bekleyenler */
	static List<ItemStack> tasanVer(ServerPlayer p, List<ItemStack> tasan) {
		List<ItemStack> kalan = new ArrayList<>();
		for (ItemStack t : tasan) {
			ItemStack s = t.copy();
			p.getInventory().add(s);
			if (!s.isEmpty()) kalan.add(s);
		}
		p.inventoryMenu.broadcastChanges();
		return kalan;
	}

	private static int sayi(String s) {
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
