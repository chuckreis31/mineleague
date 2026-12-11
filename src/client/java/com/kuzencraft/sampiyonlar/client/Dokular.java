package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** Doku yolları: textures/gui/yetenek/&lt;şampiyon&gt;_&lt;yuva&gt;.png ve textures/gui/portre/&lt;şampiyon&gt;.png */
public final class Dokular {
	private Dokular() {}

	/**
	 * Her karede çizilen dokuların kimlikleri bir kez kurulur (Ar-Ge 8 P5: HUD/minimap kare başına yeni Identifier ve metin
	 * birleştirme yapıyordu).
	 */
	private static final Map<String, Identifier> PORTRE = new ConcurrentHashMap<>();
	private static final Map<String, Identifier[]> IKON = new ConcurrentHashMap<>(), KUCUK_IKON = new ConcurrentHashMap<>();

	private static Identifier yuva(Map<String, Identifier[]> onbellek, String sampiyon, int slot, String ek) {
		if (slot < 0 || slot > 7) return Sampiyonlar.id("textures/gui/yetenek/" + sampiyon + "_" + slot + ek + ".png");
		Identifier[] dizi = onbellek.computeIfAbsent(sampiyon, k -> new Identifier[8]);
		Identifier id = dizi[slot];
		if (id == null) dizi[slot] = id = Sampiyonlar.id("textures/gui/yetenek/" + sampiyon + "_" + slot + ek + ".png");
		return id;
	}

	/** 32x32 yetenek ikonu (seçim ekranı). */
	public static Identifier ikon(String sampiyon, int slot) {
		return yuva(IKON, sampiyon, slot, "");
	}

	/** 24x24 yetenek ikonu (HUD). */
	public static Identifier kucukIkon(String sampiyon, int slot) {
		return yuva(KUCUK_IKON, sampiyon, slot, "_k");
	}

	/** 32x32 rün ikonu (araclar/run_ikonlari.py). */
	public static Identifier run(String id) {
		return Sampiyonlar.id("textures/gui/runler/" + id + ".png");
	}

	/** 32x32 rün ağacı ikonu. */
	public static Identifier runAgaci(String id) {
		return Sampiyonlar.id("textures/gui/runler/agac_" + id + ".png");
	}

	/** 32x32 stat parçası ikonu. */
	public static Identifier parca(String id) {
		return Sampiyonlar.id("textures/gui/runler/parca_" + id + ".png");
	}

	private static final Map<String, net.minecraft.world.entity.player.PlayerSkin> SKIN = new ConcurrentHashMap<>();

	/**
	 * Şampiyon skini (oyuncu modeli; pelerinsiz, geniş kollu): kare başına her oyuncu için yeni doku ve skin nesnesi kurulmasın
	 * diye şampiyon başına bir kez kurulur. {@code elytra} oyuncunun kendi elitra dokusu (değişirse yenisi kurulur).
	 */
	public static net.minecraft.world.entity.player.PlayerSkin sampiyonSkini(String sampiyon,
			net.minecraft.core.ClientAsset.Texture elytra) {
		var s = SKIN.get(sampiyon);
		// Değerle karşılaştır: skin modları (Quick Skin) her çağrıda yeni (ama eşit) elitra nesnesi kurar
		if (s == null || !java.util.Objects.equals(s.elytra(), elytra)) {
			s = new net.minecraft.world.entity.player.PlayerSkin(new net.minecraft.core.ClientAsset.ResourceTexture(Sampiyonlar.id("skin/" + sampiyon)),
					null, elytra, net.minecraft.world.entity.player.PlayerModelType.WIDE, true);
			SKIN.put(sampiyon, s);
		}
		return s;
	}

	/**
	 * Varlığın seçili şampiyonunun skini; şampiyon seçili değilse null (oyuncunun kendi / özel skini kalır: sessiz mod).
	 * Skin modlarının (Quick Skin, FabricTailor, 3D Skin Layers...) üstüne geçen kancalar bunu sorar ({@code SkinOnceligiMixin}).
	 */
	public static net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable PlayerSkin secilenSkin(
			net.minecraft.world.entity.Entity varlik, net.minecraft.core.ClientAsset.@org.jspecify.annotations.Nullable Texture elytra) {
		String secili = com.kuzencraft.sampiyonlar.champion.KitOdunc.gorunum(varlik); // ödünç kit: ele geçirilen şampiyonun skini
		return secili != null && com.kuzencraft.sampiyonlar.champion.ChampionRegistry.get(secili) != null ? sampiyonSkini(secili, elytra) : null;
	}

	/** Skin bir şampiyonun skini mi ({@link #sampiyonSkini}: {@code sampiyonlar:textures/skin/<id>.png}). */
	public static boolean sampiyonSkiniMi(net.minecraft.world.entity.player.@org.jspecify.annotations.Nullable PlayerSkin skin) {
		if (skin == null || skin.body() == null) return false;
		Identifier doku = skin.body().texturePath();
		return doku.getNamespace().equals(Sampiyonlar.MOD_ID) && doku.getPath().startsWith("textures/skin/");
	}

	/** 64x64 portre. */
	public static Identifier portre(String sampiyon) {
		return PORTRE.computeIfAbsent(sampiyon, k -> Sampiyonlar.id("textures/gui/portre/" + k + ".png"));
	}
}
