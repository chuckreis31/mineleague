package com.kuzencraft.sampiyonlar.client;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * Eşya ikonu çizen TEK yer (dükkân, alt panel, Tab tablosu, maç sonu): {@code textures/gui/esya/<id>.png} varsa o
 * (araclar/esya_ikonlari.py çizer, 16x16 özgün piksel sanat), yoksa json'daki {@code ikon} Minecraft eşyası. Kimlik bizim
 * eşyamız değilse ama bir Minecraft eşyasıysa (eski kayıt, test) o eşya çizilir.
 */
public final class EsyaIkonu {
	private EsyaIkonu() {}

	/** Eşya kimliği → dokusu (yoksa boş). Doku dosyaları oyun açıkken değişmez; kaynak paketi yenilenince {@link #unut()}. */
	private static final Map<String, Optional<Identifier>> DOKU = new ConcurrentHashMap<>();
	private static final Map<String, ItemStack> SIMGE = new ConcurrentHashMap<>();

	/** Eşyanın dokusu: jar'da (ya da kaynak paketinde) {@code textures/gui/esya/<id>.png} varsa o, yoksa null. */
	public static Identifier doku(String id) {
		if (id == null || id.isEmpty()) return null;
		return DOKU.computeIfAbsent(id, k -> Optional.ofNullable(doku(k, EsyaIkonu::kaynakVar))).orElse(null);
	}

	/** Karar (testlenebilir): yalnız bizim eşyalarımız ve dokusu {@code var} olanlar. */
	public static Identifier doku(String id, Predicate<Identifier> var) {
		if (id == null || id.isEmpty() || LolVeri.esya(id) == null || !Identifier.isValidPath(id)) return null;
		Identifier d = Sampiyonlar.id("textures/gui/esya/" + id + ".png");
		return var.test(d) ? d : null;
	}

	private static boolean kaynakVar(Identifier d) {
		return Minecraft.getInstance().getResourceManager().getResource(d).isPresent();
	}

	/** Yedek simge: bizim eşyamızsa json {@code ikon}, değilse kimliğin kendisi bir Minecraft eşyasıysa o; yoksa boş. */
	public static ItemStack simge(String id) {
		if (id == null || id.isEmpty()) return ItemStack.EMPTY;
		return SIMGE.computeIfAbsent(id, k -> {
			JsonObject e = LolVeri.esya(k);
			String ikon = e != null && e.has("ikon") ? e.get("ikon").getAsString() : k;
			Identifier rid = Identifier.tryParse(ikon);
			return rid != null && BuiltInRegistries.ITEM.containsKey(rid) ? new ItemStack(BuiltInRegistries.ITEM.getValue(rid)) : ItemStack.EMPTY;
		});
	}

	/** {@code boyut}×{@code boyut} karede eşya ikonu. 16 tam piksel; başka boyda en yakın piksel ölçeklenir (bulanıklaşmaz). */
	public static void ciz(GuiGraphicsExtractor g, String id, int x, int y, int boyut) {
		if (id == null || id.isEmpty()) return;
		Identifier d = doku(id);
		if (d != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, d, x, y, 0, 0, boyut, boyut, boyut, boyut);
			return;
		}
		ItemStack s = simge(id);
		if (s.isEmpty()) return;
		if (boyut == 16) {
			g.item(s, x, y);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(boyut / 16F, boyut / 16F);
		g.item(s, 0, 0);
		g.pose().popMatrix();
	}

	/** Kaynaklar yeniden yüklenince (F3+T, kaynak paketi) önbelleği boşalt. */
	public static void unut() {
		DOKU.clear();
		SIMGE.clear();
	}
}
