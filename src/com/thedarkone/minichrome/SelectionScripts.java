package com.thedarkone.minichrome;

import java.util.Locale;

/**
 * Scripts JavaScript usados para selecionar e copiar texto dentro da página (o menu nativo de
 * seleção do Android não aparece de forma confiável em janelas flutuantes de serviço).
 * Classe pura (sem Android) para ser testada na JVM.
 */
public final class SelectionScripts {
    private SelectionScripts() {}

    /** Seleciona a palavra sob o ponto (x, y) em pixels CSS; em campos de texto seleciona o campo todo. Retorna o texto selecionado. */
    public static String selectWordAt(float x, float y) {
        return "(function(){try{"
                + "var x=Math.round(" + num(x) + "),y=Math.round(" + num(y) + ");"
                + "var sel=window.getSelection();"
                + "var ae=document.activeElement;"
                + "if(ae&&(ae.tagName==='TEXTAREA'||(ae.tagName==='INPUT'&&!/^(checkbox|radio|button|submit|file|hidden|range|color|image)$/i.test(ae.type||'text')))){"
                + "try{ae.focus();ae.select();var t=(ae.value||'');if(t){return t;}}catch(e){}}"
                + "var range=null;"
                + "if(document.caretRangeFromPoint){range=document.caretRangeFromPoint(x,y);}"
                + "else if(document.caretPositionFromPoint){var p=document.caretPositionFromPoint(x,y);if(p){range=document.createRange();range.setStart(p.offsetNode,p.offset);range.collapse(true);}}"
                + "if(!range||!range.startContainer||range.startContainer.nodeType!==3){"
                + "var el=document.elementFromPoint(x,y);"
                + "var block=el&&el.closest?el.closest('p,li,h1,h2,h3,h4,h5,h6,td,th,blockquote,pre,code,a,label,button,span,div'):el;"
                + "if(!block)block=el;if(!block)return '';"
                + "var r=document.createRange();r.selectNodeContents(block);"
                + "if(sel){sel.removeAllRanges();sel.addRange(r);}"
                + "window.__mcAnchorNode=null;return sel?sel.toString():'';}"
                + "var node=range.startContainer,off=range.startOffset,text=node.nodeValue||'';"
                + "var isWord=function(c){return /[A-Za-z0-9_\\u00C0-\\u024F]/.test(c);};"
                + "var s=off,e=off;if(s>text.length)s=text.length;if(e>text.length)e=text.length;"
                + "while(s>0&&isWord(text.charAt(s-1)))s--;"
                + "while(e<text.length&&isWord(text.charAt(e)))e++;"
                + "if(s===e){if(e<text.length)e++;else if(s>0)s--;}"
                + "var r2=document.createRange();r2.setStart(node,s);r2.setEnd(node,e);"
                + "if(sel){sel.removeAllRanges();sel.addRange(r2);}"
                + "window.__mcAnchorNode=node;window.__mcAnchorOff=s;"
                + "return sel?sel.toString():'';"
                + "}catch(e){return '';}})()";
    }

    /** Seleciona o parágrafo/bloco de texto sob o ponto (x, y) em pixels CSS; em campos de texto seleciona o campo todo. */
    public static String selectParagraphAt(float x, float y) {
        return "(function(){try{"
                + "var x=Math.round(" + num(x) + "),y=Math.round(" + num(y) + ");"
                + "var sel=window.getSelection();"
                + "var ae=document.activeElement;"
                + "if(ae&&(ae.tagName==='TEXTAREA'||(ae.tagName==='INPUT'&&!/^(checkbox|radio|button|submit|file|hidden|range|color|image)$/i.test(ae.type||'text')))){"
                + "try{ae.focus();ae.select();var t=(ae.value||'');if(t){return t;}}catch(e){}}"
                + "var el=document.elementFromPoint(x,y);"
                + "var block=el&&el.closest?el.closest('p,li,h1,h2,h3,h4,h5,h6,td,th,blockquote,pre,article,section,div,span,a,label,button'):el;"
                + "if(!block)block=el;if(!block)return '';"
                + "var r=document.createRange();r.selectNodeContents(block);"
                + "if(sel){sel.removeAllRanges();sel.addRange(r);}"
                + "window.__mcAnchorNode=null;"
                + "return sel?sel.toString():'';"
                + "}catch(e){return '';}})()";
    }
    /** Estende a seleção atual (âncora definida em selectWordAt) até o ponto (x, y). Retorna o texto selecionado. */
    public static String extendSelectionTo(float x, float y) {
        return "(function(){try{"
                + "var sel=window.getSelection();if(!sel)return '';"
                + "var a=window.__mcAnchorNode;"
                + "if(a&&a.parentNode&&document.caretRangeFromPoint){"
                + "var range=document.caretRangeFromPoint(Math.round(" + num(x) + "),Math.round(" + num(y) + "));"
                + "if(range&&range.startContainer&&range.startContainer.nodeType===3){"
                + "var ao=window.__mcAnchorOff,b=range.startContainer,bo=range.startOffset,r=document.createRange();"
                + "if(a===b){if(bo>=ao){r.setStart(a,ao);r.setEnd(b,bo);}else{r.setStart(b,bo);r.setEnd(a,ao);}}"
                + "else if(a.compareDocumentPosition(b)&Node.DOCUMENT_POSITION_FOLLOWING){r.setStart(a,ao);r.setEnd(b,bo);}"
                + "else{r.setStart(b,bo);r.setEnd(a,ao);}"
                + "sel.removeAllRanges();sel.addRange(r);return sel.toString();}}"
                + "return sel.toString();"
                + "}catch(e){return '';}})()";
    }

    /** Seleciona todo o texto do campo ativo (input/textarea) ou da página. Retorna o texto selecionado. */
    public static String selectAll() {
        return "(function(){try{"
                + "var ae=document.activeElement;"
                + "if(ae&&(ae.tagName==='TEXTAREA'||ae.tagName==='INPUT')){"
                + "var v=(ae.value||'');ae.focus();ae.select();"
                + "try{if(ae.selectionEnd-ae.selectionStart<v.length){ae.setSelectionRange(0,v.length);}}catch(e){}"
                + "return v;}"
                + "var r=document.createRange();"
                + "if(ae&&ae.isContentEditable&&ae!==document.body){r.selectNodeContents(ae);}else{r.selectNodeContents(document.body);}"
                + "var s=window.getSelection();if(s){s.removeAllRanges();s.addRange(r);return s.toString();}"
                + "return '';"
                + "}catch(e){return '';}})()";
    }

    /** Lê o texto selecionado no momento (inclui seleção em input/textarea). Retorna string vazia se nada. */
    public static String readSelection() {
        return "(function(){try{"
                + "var s=window.getSelection();var t=s?s.toString():'';"
                + "if(!t){var ae=document.activeElement;if(ae&&(ae.tagName==='TEXTAREA'||ae.tagName==='INPUT')&&typeof ae.selectionStart==='number'&&ae.selectionEnd>ae.selectionStart){t=(ae.value||'').substring(ae.selectionStart,ae.selectionEnd);}}"
                + "return t||'';"
                + "}catch(e){return '';}})()";
    }

    /** Remove a seleção da página. */
    public static String clearSelection() {
        return "(function(){try{var s=window.getSelection();if(s)s.removeAllRanges();}catch(e){}return '';})()";
    }

    private static String num(float v) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return "0";
        return String.format(Locale.US, "%.1f", v);
    }

    /**
     * Decodifica o resultado de evaluateJavascript quando o script retorna uma string:
     * chega como literal JSON ("texto" com escapes) ou "null". Retorna null se não houver texto.
     */
    public static String parseJsonString(String json) {
        if (json == null) return null;
        String s = json.trim();
        if (s.isEmpty() || s.equals("null") || s.equals("\"\"") || s.equals("''")) return null;
        if (s.length() >= 2 && s.charAt(0) == '"' && s.charAt(s.length() - 1) == '"') {
            StringBuilder out = new StringBuilder(s.length());
            for (int i = 1; i < s.length() - 1; i++) {
                char c = s.charAt(i);
                if (c != '\\') { out.append(c); continue; }
                if (i + 1 >= s.length() - 1) break;
                char n = s.charAt(++i);
                switch (n) {
                    case 'n': out.append('\n'); break;
                    case 'r': out.append('\r'); break;
                    case 't': out.append('\t'); break;
                    case 'b': out.append('\b'); break;
                    case 'f': out.append('\f'); break;
                    case 'u':
                        if (i + 4 < s.length() - 1) {
                            try {
                                out.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                                i += 4;
                            } catch (NumberFormatException e) { out.append('u'); }
                        }
                        break;
                    case '"': out.append('"'); break;
                    case '\\': out.append('\\'); break;
                    case '/': out.append('/'); break;
                    default: out.append(n); break;
                }
            }
            String r = out.toString();
            return r.trim().isEmpty() ? null : r;
        }
        // já veio texto puro
        return s;
    }
}
