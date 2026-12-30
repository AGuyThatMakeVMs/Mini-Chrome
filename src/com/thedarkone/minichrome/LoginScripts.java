package com.thedarkone.minichrome;

import java.util.Locale;

/**
 * Scripts JavaScript do gerenciador de senhas: achar formulários de login, preencher e coletar
 * usuário/senha digitados (para oferecer "Salvar senha?"). Classe pura para ser testada na JVM.
 */
public final class LoginScripts {
    private LoginScripts() {}

    // trecho JS comum: acha o primeiro campo de senha visível e o campo de usuário mais próximo
    private static final String FIND = ""
            + "var isVis=function(el){try{var r=el.getBoundingClientRect();if(r.width<2||r.height<2)return false;"
            + "var s=getComputedStyle(el);return s.visibility!=='hidden'&&s.display!=='none'&&s.opacity!=='0';}catch(e){return false;}};"
            + "var passInputs=[];var all=document.querySelectorAll('input');"
            + "for(var i=0;i<all.length;i++){var el=all[i];var t=(el.type||'text').toLowerCase();"
            + "if(t==='password'&&isVis(el)&&!el.disabled&&!el.readOnly){passInputs.push(el);}}"
            + "var pass=passInputs.length?passInputs[passInputs.length-1]:null;"
            + "var user=null;"
            + "if(pass){var form=pass.form;var scope=form||document;"
            + "var cands=scope.querySelectorAll('input');"
            + "for(var j=0;j<cands.length;j++){var c=cands[j];var ct=(c.type||'text').toLowerCase();"
            + "if(c===pass)continue;"
            + "if((ct==='text'||ct==='email'||ct==='tel'||ct==='')&&isVis(c)&&!c.disabled&&!c.readOnly){"
            + "if(c.compareDocumentPosition(pass)&Node.DOCUMENT_POSITION_FOLLOWING){user=c;}"
            + "else if(!user&&form===null){user=c;}}}"
            + "if(!user){var prev=pass.previousElementSibling;while(prev){if(prev.tagName==='INPUT'&&/^(text|email|tel)$/i.test(prev.type||'text')){user=prev;break;}prev=prev.previousElementSibling;}}}"
            + "var site=location.hostname||'';";

    /** Detecta formulário de login. Retorna "site|temSenha(1/0)|usuario|senhaPreenchida(1/0)". */
    public static String detect() {
        return "(function(){try{" + FIND
                + "if(!pass)return site+'|0||0';"
                + "return site+'|1|'+((user&&user.value)||'').replace(/[\\r\\n|]/g,' ')+'|'+(pass.value?'1':'0');"
                + "}catch(e){return '|0||0';}})()";
    }

    /** Preenche usuário e senha no formulário de login. Retorna "1" se preencheu, "0" se não achou o formulário. */
    public static String fill(String user, String pass) {
        return "(function(){try{" + FIND
                + "if(!pass)return '0';"
                + "var setVal=function(el,v){try{var proto=el.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;"
                + "var d=Object.getOwnPropertyDescriptor(proto,'value');if(d&&d.set){d.set.call(el,v);}else{el.value=v;}"
                + "el.dispatchEvent(new Event('input',{bubbles:true}));el.dispatchEvent(new Event('change',{bubbles:true}));}catch(e){el.value=v;}};"
                + "if(user&&user.value!==undefined&&" + MiniJson.quote(user) + "!=='' ){setVal(user," + MiniJson.quote(user) + ");}"
                + "setVal(pass," + MiniJson.quote(pass) + ");"
                + "try{pass.focus();}catch(e){}"
                + "return '1';"
                + "}catch(e){return '0';}})()";
    }

    /** Lê os valores digitados no formulário (para salvar). Retorna "site|usuario|senha". */
    public static String collect() {
        return "(function(){try{" + FIND
                + "if(!pass)return '|';"
                + "return site+'|'+((user&&user.value)||'').replace(/[\\r\\n|]/g,' ')+'|'+(pass.value||'').replace(/[\\r\\n]/g,' ');"
                + "}catch(e){return '|';}})()";
    }

    /**
     * Instala o gancho de envio: quando o formulário for enviado (ou um botão de login clicado),
     * avisa o app pelo objeto JavaScript "MC" (window.MC.loginSubmit(site, usuario, senha)).
     */
    public static String hook() {
        return "(function(){try{"
                + "if(window.__mcLoginHook)return '1';window.__mcLoginHook=1;"
                + "var send=function(){try{if(!window.MC||!window.MC.loginSubmit)return;"
                + "var r=" + collect() + ";if(!r)return;var p=r.split('|');if(p.length<3)return;"
                + "var site=p[0],user=p[1],pass=r.substring(site.length+user.length+2);"
                + "if(!pass)return;var key=site+'|'+user+'|'+pass;if(window.__mcLastSent===key)return;window.__mcLastSent=key;"
                + "window.MC.loginSubmit(site,user,pass);}catch(e){}};"
                + "document.addEventListener('submit',send,true);"
                + "document.addEventListener('click',function(ev){try{var t=ev.target;var b=t&&t.closest?t.closest('button,input[type=submit],a'):null;if(!b)return;"
                + "var txt=((b.innerText||b.value||'')+'').toLowerCase();"
                + "if(/entrar|login|log in|sign in|iniciar|acessar|continuar|next|avançar/.test(txt)){setTimeout(send,60);}}catch(e){}},true);"
                + "return '1';}catch(e){return '0';}})()";
    }

    /** Lê "site|temSenha|usuario|senhaPreenchida". Devolve array com 4 posições, ou null. */
    public static String[] parseDetect(String raw) {
        String s = SelectionScripts.parseJsonString(raw);
        if (s == null) s = raw;
        if (s == null) return null;
        String[] p = s.split("\\|", 4);
        if (p.length < 4) return null;
        return p;
    }

    /** Lê "site|usuario|senha". Devolve array com 3 posições, ou null. */
    public static String[] parseCollect(String raw) {
        String s = SelectionScripts.parseJsonString(raw);
        if (s == null) s = raw;
        if (s == null) return null;
        String[] p = s.split("\\|", 3);
        if (p.length < 3) return null;
        return p;
    }

    /** true se o script de preenchimento funcionou. */
    public static boolean parseFillResult(String raw) {
        String s = SelectionScripts.parseJsonString(raw);
        if (s == null) s = raw;
        return s != null && (s.trim().equals("1") || s.trim().equals("true"));
    }

    /** Hosts de login do Google que bloqueiam WebView: abrem no navegador do sistema. */
    public static boolean isGoogleLoginUrl(String url) {
        String host = AddressBar.host(url);
        if (host == null) return false;
        host = host.toLowerCase(Locale.ROOT);
        return host.equals("accounts.google.com") || host.endsWith(".accounts.google.com")
                || host.equals("accounts.youtube.com") || host.equals("myaccount.google.com")
                || host.equals("consent.google.com") || host.equals("gds.google.com");
    }

    /** Nome do site para exibir/salvar: sem "www.". */
    public static String siteKey(String host) {
        if (host == null) return "";
        String h = host.trim().toLowerCase(Locale.ROOT);
        int scheme = h.indexOf("://");
        if (scheme >= 0) h = h.substring(scheme + 3);
        int slash = h.indexOf('/');
        if (slash >= 0) h = h.substring(0, slash);
        int colon = h.indexOf(':');
        if (colon >= 0) h = h.substring(0, colon);
        if (h.startsWith("www.")) h = h.substring(4);
        return h;
    }
}
