package com.freeflow.bubble;

/** Regional flavours for the instant translator: answer like a local, with the neutral version underneath. */
final class Dialects {
    private Dialects() { }

    static final class D {
        final String id, flag, label, base, baseName, region;
        D(String id, String flag, String label, String base, String baseName, String region) {
            this.id = id; this.flag = flag; this.label = label; this.base = base; this.baseName = baseName; this.region = region;
        }
        String chip() { return flag + "  " + label; }
    }

    static final D[] ALL = {
            new D("es-CO", "🇨🇴", "Spanish · Colombia", "es", "Spanish", "Colombia (everyday Medellín / paisa speech)"),
            new D("es-MX", "🇲🇽", "Spanish · Mexico", "es", "Spanish", "Mexico"),
            new D("es-AR", "🇦🇷", "Spanish · Argentina", "es", "Spanish", "Argentina (rioplatense, voseo)"),
            new D("es-CL", "🇨🇱", "Spanish · Chile", "es", "Spanish", "Chile"),
            new D("es-PE", "🇵🇪", "Spanish · Peru", "es", "Spanish", "Peru"),
            new D("es-VE", "🇻🇪", "Spanish · Venezuela", "es", "Spanish", "Venezuela"),
            new D("es-CU", "🇨🇺", "Spanish · Caribbean", "es", "Spanish", "the Caribbean (Cuba, Dominican Republic, Puerto Rico)"),
            new D("es-ES", "🇪🇸", "Spanish · Spain", "es", "Spanish", "Spain"),
            new D("es", "🌎", "Spanish · neutral", "es", "Spanish", ""),
            new D("fr-BE", "🇧🇪", "French · Belgium", "fr", "French", "Belgium (Brussels / Wallonia)"),
            new D("fr-FR", "🇫🇷", "French · France", "fr", "French", "France"),
            new D("fr-CA", "🇨🇦", "French · Québec", "fr", "French", "Québec"),
            new D("fr-CH", "🇨🇭", "French · Switzerland", "fr", "French", "French-speaking Switzerland"),
            new D("pt-BR", "🇧🇷", "Portuguese · Brazil", "pt", "Portuguese", "Brazil"),
            new D("pt-PT", "🇵🇹", "Portuguese · Portugal", "pt", "Portuguese", "Portugal"),
            new D("en-US", "🇺🇸", "English · US", "en", "English", "the United States"),
            new D("en-GB", "🇬🇧", "English · UK", "en", "English", "the United Kingdom"),
            new D("en-AU", "🇦🇺", "English · Australia", "en", "English", "Australia"),
            new D("en-CA", "🇨🇦", "English · Canada", "en", "English", "Canada"),
            new D("de-DE", "🇩🇪", "German · Germany", "de", "German", "Germany"),
            new D("de-AT", "🇦🇹", "German · Austria", "de", "German", "Austria"),
            new D("de-CH", "🇨🇭", "German · Switzerland", "de", "German", "Switzerland (Swiss German flavour, written in standard spelling)"),
            new D("it-IT", "🇮🇹", "Italian", "it", "Italian", "Italy"),
            new D("nl-NL", "🇳🇱", "Dutch · Netherlands", "nl", "Dutch", "the Netherlands"),
            new D("nl-BE", "🇧🇪", "Dutch · Flanders", "nl", "Dutch", "Flanders (Belgium)"),
            new D("ja", "🇯🇵", "Japanese", "ja", "Japanese", ""),
            new D("zh", "🇨🇳", "Chinese (Mandarin)", "zh", "Chinese", ""),
            new D("ko", "🇰🇷", "Korean", "ko", "Korean", ""),
    };

    static D byId(String id) {
        for (D d : ALL) if (d.id.equals(id)) return d;
        return ALL[0];
    }

    /** "es-CO" → Locale for text-to-speech. */
    static java.util.Locale locale(D d) {
        String[] p = d.id.split("-");
        return p.length > 1 ? new java.util.Locale(p[0], p[1]) : new java.util.Locale(p[0]);
    }
}
