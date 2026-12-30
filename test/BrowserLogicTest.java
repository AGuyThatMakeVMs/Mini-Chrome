import com.thedarkone.minichrome.AddressBar;
import com.thedarkone.minichrome.BrowserGeometry;
import com.thedarkone.minichrome.FileChooserSpec;
import com.thedarkone.minichrome.MiniJson;
import com.thedarkone.minichrome.Suggestions;
import com.thedarkone.minichrome.Downloads;
import com.thedarkone.minichrome.LoginScripts;
import com.thedarkone.minichrome.SelectionScripts;
/** Teste de unidade na JVM (sem Android) da barra de endereço e da geometria da janela do Mini Chrome. */
public class BrowserLogicTest {
    private static int passed = 0;
    private static int failed = 0;
    private static void eq(String name, Object expected, Object actual) {
        if (expected == null ? actual == null : expected.equals(actual)) {
            passed++;
        } else {
            failed++;
            System.out.println("FALHOU  " + name + "  esperado=" + expected + "  obtido=" + actual);
        }
    }
    public static void main(String[] args) {
        // ================= AddressBar =================
        eq("HOME", "https://www.google.com/", AddressBar.HOME);
        eq("toUrl null", null, AddressBar.toUrl(null));
        eq("toUrl vazio", null, AddressBar.toUrl(""));
        eq("toUrl espacos", null, AddressBar.toUrl("   "));
        eq("toUrl https", "https://example.com/", AddressBar.toUrl("https://example.com/"));
        eq("toUrl http", "http://example.com", AddressBar.toUrl("http://example.com"));
        eq("toUrl http espaco", "http://example.com/a%20b", AddressBar.toUrl("http://example.com/a b"));
        eq("toUrl maiuscula", "HTTPS://Example.com", AddressBar.toUrl("HTTPS://Example.com"));
        eq("toUrl www", "https://www.youtube.com", AddressBar.toUrl("www.youtube.com"));
        eq("toUrl dominio", "https://example.com", AddressBar.toUrl("example.com"));
        eq("toUrl dominio caminho", "https://roblox.com/games/1", AddressBar.toUrl("roblox.com/games/1"));
        eq("toUrl localhost", "https://localhost:8080", AddressBar.toUrl("localhost:8080"));
        eq("toUrl about", "about:blank", AddressBar.toUrl("about:blank"));
        eq("toUrl data", "data:text/html,oi", AddressBar.toUrl("data:text/html,oi"));
        eq("toUrl busca", AddressBar.SEARCH + "mm2%20valores", AddressBar.toUrl("mm2 valores"));
        eq("toUrl busca 1 palavra", AddressBar.SEARCH + "roblox", AddressBar.toUrl("roblox"));
        eq("toUrl busca acento", AddressBar.SEARCH + "pre%C3%A7os%20mm2", AddressBar.toUrl("preços mm2"));
        eq("toUrl busca com ponto e espaco", AddressBar.SEARCH + "site.com%20teste", AddressBar.toUrl("site.com teste"));

        eq("host true simples", true, AddressBar.looksLikeHost("site.com"));
        eq("host true br", true, AddressBar.looksLikeHost("sub.site.com.br"));
        eq("host true caminho", true, AddressBar.looksLikeHost("site.com/a/b?x=1"));
        eq("host true query", true, AddressBar.looksLikeHost("site.com?x=1"));
        eq("host true localhost", true, AddressBar.looksLikeHost("localhost"));
        eq("host true localhost porta", true, AddressBar.looksLikeHost("localhost:8080"));
        eq("host true porta", true, AddressBar.looksLikeHost("site.com:443"));
        eq("host true hifen", true, AddressBar.looksLikeHost("darkvalues-mm2.pages.dev"));
        eq("host false palavra", false, AddressBar.looksLikeHost("gato"));
        eq("host false sem tld", false, AddressBar.looksLikeHost("site"));
        eq("host false tld 1 letra", false, AddressBar.looksLikeHost("site.c"));
        eq("host false tld numero", false, AddressBar.looksLikeHost("site.123"));
        eq("host false espaco", false, AddressBar.looksLikeHost("dois nomes.com"));
        eq("host false porta ruim", false, AddressBar.looksLikeHost("site.com:abc"));
        eq("host false porta vazia", false, AddressBar.looksLikeHost("site.com:"));
        eq("host false vazio", false, AddressBar.looksLikeHost(""));
        eq("host false null", false, AddressBar.looksLikeHost(null));
        eq("host false ponto inicial", false, AddressBar.looksLikeHost(".com"));
        eq("host false ponto final", false, AddressBar.looksLikeHost("site."));
        eq("host false so caminho", false, AddressBar.looksLikeHost("/caminho"));

        eq("display https", "example.com", AddressBar.display("https://example.com/"));
        eq("display http", "example.com", AddressBar.display("http://example.com/"));
        eq("display www", "youtube.com", AddressBar.display("https://www.youtube.com/"));
        eq("display caminho", "example.com/a/b", AddressBar.display("https://example.com/a/b"));
        eq("display query", "google.com/search?q=mm2", AddressBar.display("https://www.google.com/search?q=mm2"));
        eq("display null", "", AddressBar.display(null));
        eq("display about", "about:blank", AddressBar.display("about:blank"));

        eq("host youtube", "youtube.com", AddressBar.host("https://www.youtube.com/watch?v=1"));
        eq("host darkvalues", "example.com", AddressBar.host("https://example.com/"));
        eq("host roblox", "roblox.com", AddressBar.host("https://roblox.com/games/1"));
        eq("host null", "Nova aba", AddressBar.host(null));
        eq("host vazio", "Nova aba", AddressBar.host(""));

        eq("scheme https", "https", AddressBar.scheme("https://x.com"));
        eq("scheme http", "http", AddressBar.scheme("HTTP://x.com"));
        eq("scheme about", "about", AddressBar.scheme("about:blank"));
        eq("scheme vazio", "", AddressBar.scheme(null));
        eq("scheme mailto", "", AddressBar.scheme("mailto:a@b.com"));

        eq("isWebUrl https", true, AddressBar.isWebUrl("https://example.com/"));
        eq("isWebUrl http", true, AddressBar.isWebUrl("http://example.com"));
        eq("isWebUrl about", true, AddressBar.isWebUrl("about:blank"));
        eq("isWebUrl javascript", false, AddressBar.isWebUrl("javascript:alert(1)"));
        eq("isWebUrl intent", false, AddressBar.isWebUrl("intent://x#Intent;end"));
        eq("isWebUrl mailto", false, AddressBar.isWebUrl("mailto:a@b.com"));
        eq("isWebUrl tel", false, AddressBar.isWebUrl("tel:123"));
        eq("isWebUrl file", false, AddressBar.isWebUrl("file:///sdcard/a.html"));
        eq("isWebUrl null", false, AddressBar.isWebUrl(null));

        // ================= BrowserGeometry =================
        BrowserGeometry g = new BrowserGeometry();
        eq("minW dp", 240, BrowserGeometry.MIN_W_DP);
        eq("minH dp", 280, BrowserGeometry.MIN_H_DP);
        eq("minW px 2.75", 660, BrowserGeometry.minWidthPx(2.75f));
        eq("minH px 2.75", 770, BrowserGeometry.minHeightPx(2.75f));
        eq("nao colocado", false, g.placed());

        g.setScreen(1080, 1920, 60, 48);
        g.setMinSize(660, 770);
        g.placeDefault();
        eq("placed", true, g.placed());
        eq("place w", 1037, g.w());
        eq("place h", 1232, g.h());
        eq("place x", 22, g.x());
        eq("place y", 169, g.y());
        eq("workTop", 60, g.workTop());
        eq("workBottom", 1872, g.workBottom());
        eq("workHeight", 1812, g.workHeight());
        eq("current", "22,169,1037,1232", rect(g.current()));
        eq("paddingTop padrao", 0, g.paddingTop());
        eq("paddingBottom padrao", 0, g.paddingBottom());

        // arrastar: não sai da área útil
        g.moveBy(10000, 10000);
        eq("arrasta max x", 43, g.x());
        eq("arrasta max y", 640, g.y());
        g.moveBy(-10000, -10000);
        eq("arrasta min x", 0, g.x());
        eq("arrasta min y", 60, g.y());
        g.moveBy(50, -30);
        eq("arrasta normal x (limite direito)", 43, g.x());
        eq("arrasta normal y", 60, g.y());

        // redimensionar: respeita mínimo e máximo
        g.resizeBy(-5000, -5000);
        eq("resize min w", 660, g.w());
        eq("resize min h", 770, g.h());
        g.resizeBy(5000, 5000);
        eq("resize max w", 1080, g.w());
        eq("resize max h", 1812, g.h());
        eq("resize x limitado a tela", 0, g.x());
        eq("resize y fixo", 60, g.y());

        // maximizar / restaurar
        g.resizeBy(-300, -400);
        int w0 = g.w(), h0 = g.h();
        g.setMaximized(true);
        eq("maximizado", true, g.maximized());
        eq("current max", "0,0,1080,1920", rect(g.current()));
        eq("paddingTop max", 60, g.paddingTop());
        eq("paddingBottom max", 48, g.paddingBottom());
        g.moveBy(100, 100);
        g.resizeBy(-100, -100);
        eq("max ignora mover/redimensionar", "0,0,1080,1920", rect(g.current()));
        g.toggleMaximized();
        eq("restaurado", false, g.maximized());
        eq("restaura tamanho w", w0, g.w());
        eq("restaura tamanho h", h0, g.h());
        g.toggleMaximized();
        eq("toggle maximiza", true, g.maximized());
        g.setMaximized(false);

        // minimizar
        g.setMinimized(true);
        eq("minimizado", true, g.minimized());
        g.setMinimized(false);
        eq("restaurado de minimizado", false, g.minimized());

        // restaurar geometria salva
        eq("restore zero falha", false, g.restore(0, 0, 0, 0, false));
        eq("restore ok", true, g.restore(100, 200, 700, 900, false));
        eq("restore current", "100,200,700,900", rect(g.current()));
        eq("restore ok max", true, g.restore(100, 200, 700, 900, true));
        eq("restore max current", "0,0,1080,1920", rect(g.current()));
        g.setMaximized(false);
        eq("restore fora da tela", true, g.restore(-50, -50, 2000, 3000, false));
        eq("restore clamp w", 1080, g.w());
        eq("restore clamp h", 1812, g.h());
        eq("restore clamp x", 0, g.x());
        eq("restore clamp y", 60, g.y());

        // tela mudou (rotação / tela menor): a janela continua dentro da área útil
        g.restore(100, 200, 700, 900, false);
        g.setScreen(720, 1280, 50, 40);
        eq("gira w", 700, g.w());
        eq("gira h", 900, g.h());
        eq("gira x", 20, g.x());
        eq("gira y", 200, g.y());

        // tela muito pequena: tamanho mínimo é limitado ao tamanho da tela
        BrowserGeometry small = new BrowserGeometry();
        small.setMinSize(660, 770);
        small.setScreen(320, 480, 0, 0);
        small.placeDefault();
        eq("pequena w", 320, small.w());
        eq("pequena h", 480, small.h());
        eq("pequena x", 0, small.x());
        eq("pequena y", 0, small.y());

        // placeDefault em paisagem
        BrowserGeometry land = new BrowserGeometry();
        land.setMinSize(660, 770);
        land.setScreen(1920, 1080, 48, 0);
        land.placeDefault();
        eq("paisagem w", 1843, land.w());
        eq("paisagem h", Math.max(770, Math.round(1032 * 0.68f)), land.h());
        eq("paisagem x", Math.round((1920 - 1843) / 2f), land.x());
        eq("paisagem y", 48 + Math.round(1032 * 0.06f), land.y());

        // ================= redimensionar puxando bordas e cantos (v2) =================
        BrowserGeometry a = new BrowserGeometry();
        a.setScreen(1080, 1920, 60, 48);
        a.setMinSize(660, 770);
        a.restore(100, 200, 700, 900, false);
        a.resizeByEdge(BrowserGeometry.EDGE_RIGHT | BrowserGeometry.EDGE_BOTTOM, 50, 30);
        eq("canto direito/inferior cresce", "100,200,750,930", rect(a.current()));
        a.resizeByEdge(BrowserGeometry.EDGE_RIGHT | BrowserGeometry.EDGE_BOTTOM, -5000, -5000);
        eq("canto respeita minimo", "100,200,660,770", rect(a.current()));
        a.resizeByEdge(BrowserGeometry.EDGE_RIGHT, 5000, 0);
        eq("borda direita limite da tela", "100,200,980,770", rect(a.current()));

        BrowserGeometry b = new BrowserGeometry();
        b.setScreen(1080, 1920, 60, 48);
        b.setMinSize(660, 770);
        b.restore(100, 200, 700, 900, false);
        b.resizeByEdge(BrowserGeometry.EDGE_LEFT, 50, 0);
        eq("borda esquerda encolhe ate o minimo", "140,200,660,900", rect(b.current()));
        b.resizeByEdge(BrowserGeometry.EDGE_LEFT, -100, 0);
        eq("borda esquerda cresce para a esquerda", "40,200,760,900", rect(b.current()));
        b.resizeByEdge(BrowserGeometry.EDGE_LEFT, -1000, 0);
        eq("borda esquerda limite da tela", "0,200,800,900", rect(b.current()));
        b.resizeByEdge(BrowserGeometry.EDGE_LEFT, 1000, 0);
        eq("borda esquerda volta ao minimo", "140,200,660,900", rect(b.current()));

        BrowserGeometry c = new BrowserGeometry();
        c.setScreen(1080, 1920, 60, 48);
        c.setMinSize(660, 770);
        c.restore(100, 200, 700, 900, false);
        c.resizeByEdge(BrowserGeometry.EDGE_TOP, 0, 50);
        eq("borda topo desce e encolhe", "100,250,700,850", rect(c.current()));
        c.resizeByEdge(BrowserGeometry.EDGE_TOP, 0, 1000);
        eq("borda topo respeita minimo", "100,330,700,770", rect(c.current()));
        c.resizeByEdge(BrowserGeometry.EDGE_TOP, 0, -100);
        eq("borda topo sobe e cresce", "100,230,700,870", rect(c.current()));
        c.resizeByEdge(BrowserGeometry.EDGE_TOP, 0, -1000);
        eq("borda topo limite da barra de status", "100,60,700,1040", rect(c.current()));
        c.resizeByEdge(BrowserGeometry.EDGE_BOTTOM, 0, 1000);
        eq("borda inferior limite da barra de navegacao", "100,60,700,1812", rect(c.current()));

        BrowserGeometry d = new BrowserGeometry();
        d.setScreen(1080, 1920, 60, 48);
        d.setMinSize(660, 770);
        d.restore(100, 200, 700, 900, false);
        d.setMaximized(true);
        d.resizeByEdge(BrowserGeometry.EDGE_RIGHT | BrowserGeometry.EDGE_BOTTOM, 50, 50);
        eq("bordas ignoradas maximizado", "0,0,1080,1920", rect(d.current()));
        d.setMaximized(false);
        eq("bordas mantem tamanho ao restaurar", "100,200,700,900", rect(d.current()));

        // ================= FileChooserSpec (v2.1: input type=file) =================
        FileChooserSpec f0 = FileChooserSpec.parse(null, false, false);
        eq("fc null → */*", "*/*", f0.mimeTypes[0]);
        eq("fc null pickerType", "*/*", f0.pickerType());
        eq("fc null sem extra", false, f0.useExtraMimeTypes());
        eq("fc null multiple", false, f0.allowMultiple);
        eq("fc null capture", false, f0.capture);
        FileChooserSpec fEmpty = FileChooserSpec.parse(new String[]{""}, true, false);
        eq("fc vazio → */*", "*/*", fEmpty.mimeTypes[0]);
        eq("fc multiple repassado", true, fEmpty.allowMultiple);
        FileChooserSpec fImg = FileChooserSpec.parse(new String[]{"image/*"}, false, false);
        eq("fc image/* unico", "image/*", fImg.pickerType());
        eq("fc image/* sem extra", false, fImg.useExtraMimeTypes());
        eq("fc imageOnly", true, fImg.imageOnly);
        FileChooserSpec fCap = FileChooserSpec.parse(new String[]{"image/*"}, false, true);
        eq("fc capture em imagem", true, fCap.capture);
        FileChooserSpec fCapPdf = FileChooserSpec.parse(new String[]{"image/*,application/pdf"}, false, true);
        eq("fc capture so com imagem", false, fCapPdf.capture);
        eq("fc misto imageOnly", false, fCapPdf.imageOnly);
        eq("fc misto pickerType", "*/*", fCapPdf.pickerType());
        eq("fc misto usa EXTRA_MIME_TYPES", true, fCapPdf.useExtraMimeTypes());
        eq("fc misto qtd", 2, fCapPdf.mimeTypes.length);
        eq("fc misto 0", "image/*", fCapPdf.mimeTypes[0]);
        eq("fc misto 1", "application/pdf", fCapPdf.mimeTypes[1]);
        FileChooserSpec fExt = FileChooserSpec.parse(new String[]{".jpg, .PNG"}, false, false);
        eq("fc extensões qtd", 2, fExt.mimeTypes.length);
        eq("fc .jpg", "image/jpeg", fExt.mimeTypes[0]);
        eq("fc .PNG", "image/png", fExt.mimeTypes[1]);
        eq("fc extensões imageOnly", true, fExt.imageOnly);
        FileChooserSpec fStar = FileChooserSpec.parse(new String[]{"image/*, */*, video/mp4"}, false, false);
        eq("fc */* colapsa", 1, fStar.mimeTypes.length);
        eq("fc */* colapsa valor", "*/*", fStar.mimeTypes[0]);
        FileChooserSpec fParam = FileChooserSpec.parse(new String[]{"IMAGE/WEBP;q=0.9", " text/plain ; charset=utf-8 "}, false, false);
        eq("fc parâmetro webp", "image/webp", fParam.mimeTypes[0]);
        eq("fc parâmetro txt", "text/plain", fParam.mimeTypes[1]);
        FileChooserSpec fDup = FileChooserSpec.parse(new String[]{"image/png,image/png,.png"}, false, false);
        eq("fc duplicados removidos", 1, fDup.mimeTypes.length);
        FileChooserSpec fBad = FileChooserSpec.parse(new String[]{"lixo/", "/", "texto sem barra", "xyz"}, false, false);
        eq("fc inválidos → */*", "*/*", fBad.mimeTypes[0]);
        eq("fc inválidos qtd", 1, fBad.mimeTypes.length);
        FileChooserSpec fX = FileChooserSpec.parse(new String[]{"image/x-*"}, false, false);
        eq("fc image/x-* → image/*", "image/*", fX.mimeTypes[0]);
        eq("fc vídeo extensão", "video/mp4", FileChooserSpec.normalizeToken(".mp4"));
        eq("fc áudio extensão", "audio/mpeg", FileChooserSpec.normalizeToken("mp3"));
        eq("fc docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", FileChooserSpec.extensionToMime("docx"));
        eq("fc abreviado image", "image/*", FileChooserSpec.normalizeToken("image"));
        eq("fc nulo token", null, FileChooserSpec.normalizeToken(null));
        eq("fc só ponto", null, FileChooserSpec.normalizeToken("."));

        // ================= SelectionScripts (v2.1: seleção/cópia de texto) =================
        String sw = SelectionScripts.selectWordAt(12.34f, 56.78f);
        eq("sel selectWordAt contém caretRangeFromPoint", true, sw.contains("caretRangeFromPoint"));
        eq("sel selectWordAt x", true, sw.contains("Math.round(12.3)"));
        eq("sel selectWordAt y", true, sw.contains("Math.round(56.8)"));
        eq("sel selectWordAt retorna texto", true, sw.contains("return sel?sel.toString():''"));
        eq("sel selectWordAt campos de texto", true, sw.contains("ae.select()"));
        eq("sel selectWordAt NaN", true, SelectionScripts.selectWordAt(Float.NaN, Float.POSITIVE_INFINITY).contains("Math.round(0)"));
        String ex = SelectionScripts.extendSelectionTo(1f, 2f);
        eq("sel extend usa âncora", true, ex.contains("__mcAnchorNode"));
        eq("sel extend coordenadas", true, ex.contains("Math.round(1.0)") && ex.contains("Math.round(2.0)"));
        eq("sel extend ordem do documento", true, ex.contains("compareDocumentPosition"));
        eq("sel selectAll", true, SelectionScripts.selectAll().contains("selectNodeContents(document.body)"));
        eq("sel selectAll input", true, SelectionScripts.selectAll().contains("setSelectionRange(0,v.length)"));
        eq("sel readSelection", true, SelectionScripts.readSelection().contains("selectionStart"));
        eq("sel clearSelection", true, SelectionScripts.clearSelection().contains("removeAllRanges"));
        eq("sel parse simples", "olá mundo", SelectionScripts.parseJsonString("\"olá mundo\""));
        eq("sel parse escapes", "a\"b\\c\nd", SelectionScripts.parseJsonString("\"a\\\"b\\\\c\\nd\""));
        eq("sel parse unicode", "Açúcar", SelectionScripts.parseJsonString("\"A\\u00e7\\u00facar\""));
        eq("sel parse tab", "a\tb", SelectionScripts.parseJsonString("\"a\\tb\""));
        eq("sel parse vazio", null, SelectionScripts.parseJsonString("\"\""));
        eq("sel parse só espaços", null, SelectionScripts.parseJsonString("\"   \\n \""));
        eq("sel parse null", null, SelectionScripts.parseJsonString(null));
        eq("sel parse null literal", null, SelectionScripts.parseJsonString("null"));
        eq("sel parse vazio literal", null, SelectionScripts.parseJsonString(""));
        eq("sel parse texto puro", "texto", SelectionScripts.parseJsonString("texto"));
        eq("sel parse barra", "a/b", SelectionScripts.parseJsonString("\"a\\/b\""));

        // ---------------- v2.2: MiniJson ----------------
        eq("json quote", "\"a\\\"b\\nc\"", MiniJson.quote("a\"b\nc"));
        eq("json quote nulo", "null", MiniJson.quote(null));
        eq("json array", "[\"a\",\"b\"]", MiniJson.encodeArray(java.util.Arrays.asList("a", "b")));
        eq("json array vazio", "[]", MiniJson.encodeArray(new java.util.ArrayList<String>()));
        eq("json parseString", "olá \"mundo\"", MiniJson.parseString("\"ol\\u00e1 \\\"mundo\\\"\""));
        eq("json parseString null", null, MiniJson.parseString("null"));
        java.util.List<String> arr = MiniJson.parseStringArray("[\"x\",\"y\\nz\",\"\"]");
        eq("json parseStringArray tam", 3, arr.size());
        eq("json parseStringArray 1", "y\nz", arr.get(1));
        eq("json parseStringArray vazio", 0, MiniJson.parseStringArray("[]").size());
        eq("json parseStringArray null", 0, MiniJson.parseStringArray(null).size());
        eq("json toLong", 42L, MiniJson.toLong("42", -1L));
        eq("json toLong inválido", -1L, MiniJson.toLong("abc", -1L));
        java.util.Map<String, String> flat = MiniJson.parseFlatObject("{\"a\":\"1\",\"b\":\"dois\"}");
        eq("json flat a", "1", flat.get("a"));
        eq("json flat b", "dois", flat.get("b"));
        java.util.List<String> objs = MiniJson.splitObjectArray("[{\"a\":\"1\"},{\"a\":\"2\"}]");
        eq("json splitObjectArray", 2, objs.size());
        eq("json splitObjectArray 2", "{\"a\":\"2\"}", objs.get(1));

        // ---------------- v2.2: Suggestions ----------------
        eq("suggest url", "https://suggestqueries.google.com/complete/search?client=firefox&hl=pt&q=roblox%20mm2", Suggestions.suggestUrl("roblox mm2", "pt-BR"));
        java.util.List<String> sg = Suggestions.parseSuggest("[\"mm2\",[\"mm2 valores\",\"mm2 trade\"]]");
        eq("suggest parse tam", 2, sg.size());
        eq("suggest parse 1", "mm2 valores", sg.get(0));
        eq("suggest parse inválido", 0, Suggestions.parseSuggest("nada").size());
        eq("suggest parse vazio", 0, Suggestions.parseSuggest(null).size());
        java.util.List<String> hist = new java.util.ArrayList<>();
        for (int i = 0; i < 35; i++) hist = Suggestions.pushHistory(hist, "pesquisa " + i);
        eq("suggest histórico limitado", Suggestions.MAX_HISTORY, hist.size());
        eq("suggest histórico mais novo primeiro", "pesquisa 34", hist.get(0));
        hist = Suggestions.pushHistory(hist, "pesquisa 34");
        eq("suggest histórico sem repetir", Suggestions.MAX_HISTORY, hist.size());
        eq("suggest histórico repetido vai para o topo", "pesquisa 34", hist.get(0));
        java.util.List<String> f = Suggestions.filterHistory(java.util.Arrays.asList("roblox mm2", "valor mm2", "outro"), "mm2");
        eq("suggest filtro histórico", 2, f.size());
        eq("suggest filtro 1", "roblox mm2", f.get(0));
        eq("suggest filtro vazio devolve tudo", 3, Suggestions.filterHistory(java.util.Arrays.asList("a", "b", "c"), "").size());
        java.util.List<String> merged = Suggestions.merge(java.util.Arrays.asList("mm2"), java.util.Arrays.asList("mm2", "mm2 valores", "mm2 trade", "mm2 valores"));
        eq("suggest merge sem repetir", 3, merged.size());
        eq("suggest merge ordem", "mm2 valores", merged.get(1));
        eq("suggest merge limite", Suggestions.MAX_ITEMS, Suggestions.merge(new java.util.ArrayList<String>(), java.util.Arrays.asList("1","2","3","4","5","6","7","8","9","10")).size());
        java.util.List<String> rm = Suggestions.removeHistory(java.util.Arrays.asList("a", "b", "c"), "b");
        eq("suggest remove histórico", 2, rm.size());
        eq("suggest looksLikeAddress url", true, Suggestions.looksLikeAddress("darkvalues-mm2.pages.dev"));
        eq("suggest looksLikeAddress http", true, Suggestions.looksLikeAddress("https://exemplo.com"));
        eq("suggest looksLikeAddress frase", false, Suggestions.looksLikeAddress("mm2 valores"));

        // ---------------- v2.2: Downloads ----------------
        eq("downloads formatSize bytes", "512 B", Downloads.formatSize(512));
        eq("downloads formatSize KB", "1,5 KB", Downloads.formatSize(1536));
        eq("downloads formatSize MB", "2,0 MB", Downloads.formatSize(2L * 1024 * 1024));
        eq("downloads formatSize GB", "1,0 GB", Downloads.formatSize(1024L * 1024 * 1024));
        Downloads.Entry de = new Downloads.Entry(7L, "foto.png", "https://x/foto.png", "image/png", 1700000000000L);
        de.total = 1000; de.done = 250; de.status = Downloads.STATUS_RUNNING;
        eq("downloads percent", 25, de.percent());
        eq("downloads isRunning", true, de.isRunning());
        java.util.List<Downloads.Entry> dl = new java.util.ArrayList<>();
        dl = Downloads.push(dl, de);
        Downloads.Entry de2 = new Downloads.Entry(8L, "video.mp4", "https://x/v.mp4", "video/mp4", 1700000001000L);
        de2.total = 5000; de2.done = 5000; de2.status = Downloads.STATUS_DONE;
        dl = Downloads.push(dl, de2);
        String dlJson = Downloads.toJson(dl);
        java.util.List<Downloads.Entry> dl2 = Downloads.fromJson(dlJson);
        eq("downloads json ida e volta", 2, dl2.size());
        eq("downloads json nome", "video.mp4", dl2.get(0).name);
        eq("downloads json status", Downloads.STATUS_DONE, dl2.get(0).status);
        eq("downloads json total", 5000L, dl2.get(0).total);
        eq("downloads json mais novo primeiro", 8L, dl2.get(0).id);
        eq("downloads find", "foto.png", Downloads.find(dl2, 7L).name);
        eq("downloads update", true, Downloads.update(dl2, 7L, 1000, 1000, Downloads.STATUS_DONE));
        eq("downloads update percent", 100, Downloads.find(dl2, 7L).percent());
        eq("downloads update inexistente", false, Downloads.update(dl2, 99L, 1, 1, 1));
        dl2 = Downloads.remove(dl2, 8L);
        eq("downloads remove", 1, dl2.size());
        eq("downloads fromJson inválido", 0, Downloads.fromJson("xxx").size());
        eq("downloads formatDate vazio", "", Downloads.formatDate(0));

        // ---------------- v2.2: LoginScripts ----------------
        eq("login google accounts", true, LoginScripts.isGoogleLoginUrl("https://accounts.google.com/v3/signin/identifier"));
        eq("login google youtube", true, LoginScripts.isGoogleLoginUrl("https://accounts.youtube.com/accounts/SetSID"));
        eq("login google myaccount", true, LoginScripts.isGoogleLoginUrl("https://myaccount.google.com/"));
        eq("login google outro", false, LoginScripts.isGoogleLoginUrl("https://google.com/search?q=x"));
        eq("login google falso", false, LoginScripts.isGoogleLoginUrl("https://evil.com/accounts.google.com"));
        eq("login siteKey host", "chatgpt.com", LoginScripts.siteKey("https://chatgpt.com/auth/login"));
        eq("login siteKey www", "chatgpt.com", LoginScripts.siteKey("www.chatgpt.com"));
        eq("login siteKey vazio", "", LoginScripts.siteKey(""));
        eq("login parseDetect", "github.com", LoginScripts.parseDetect("\"github.com|1|octocat|0\"")[0]);
        eq("login parseDetect temSenha", "1", LoginScripts.parseDetect("\"github.com|1|octocat|0\"")[1]);
        eq("login parseDetect preenchida", "0", LoginScripts.parseDetect("\"github.com|1|octocat|0\"")[3]);
        eq("login parseDetect nulo", null, LoginScripts.parseDetect("null"));
        eq("login parseCollect usuario", "ana", LoginScripts.parseCollect("\"site.com|ana|segredo\"")[1]);
        eq("login parseCollect senha", "segredo", LoginScripts.parseCollect("\"site.com|ana|segredo\"")[2]);
        eq("login parseFillResult true", true, LoginScripts.parseFillResult("1"));
        eq("login parseFillResult false", false, LoginScripts.parseFillResult("0"));
        eq("login parseFillResult null", false, LoginScripts.parseFillResult(null));
        eq("login detect script", true, LoginScripts.detect().contains("password"));
        eq("login hook script", true, LoginScripts.hook().contains("loginSubmit"));
        eq("login fill script", true, LoginScripts.fill("a", "b").contains("a"));
        eq("login collect script", true, LoginScripts.collect().contains("return"));

        // ---------------- v2.2: BrowserGeometry.refit (rotação) ----------------
        BrowserGeometry gr = new BrowserGeometry();
        gr.setScreen(1080, 2400, 80, 100);
        gr.setMinSize(600, 700);
        gr.placeDefault();
        int rx = gr.x(), ry = gr.y(), rw = gr.w(), rh = gr.h();
        eq("refit retrato: dentro da tela", true, rx >= 0 && ry >= 80 && rx + rw <= 1080 && ry + rh <= 2300);
        gr.refit(2400, 1080, 80, 60);
        eq("refit paisagem: largura dentro", true, gr.x() >= 0 && gr.x() + gr.w() <= 2400);
        eq("refit paisagem: altura dentro", true, gr.y() >= 80 && gr.y() + gr.h() <= 1020);
        eq("refit paisagem: não fica minúscula", true, gr.w() >= 600 && gr.h() >= 700);
        gr.setMaximized(true);
        gr.refit(1080, 2400, 80, 100);
        eq("refit maximizada volta ao tamanho da tela", "0,0,1080,2400", rect(gr.current()));
        gr.setMaximized(false);
        gr.refit(2400, 1080, 80, 60);
        eq("refit restaurada: cabe na paisagem", true, gr.x() + gr.w() <= 2400 && gr.y() + gr.h() <= 1020);
        eq("refit mantém placed", true, gr.placed());
        System.out.println("BrowserLogicTest: " + passed + " verificações OK, " + failed + " falharam");
        if (failed > 0) System.exit(1);
    }
    private static String rect(BrowserGeometry.Rect r) { return r.x + "," + r.y + "," + r.w + "," + r.h; }
}
