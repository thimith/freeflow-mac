package com.freeflow.bubble;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** The app's own screens in the phone's language: English (default), French or Spanish. Keyed by the English text. */
public final class L {
    private L() { }
    private static final Map<String, String> FR = new HashMap<>(), ES = new HashMap<>();

    private static void add(String en, String fr, String es) { FR.put(en, fr); ES.put(en, es); }

    static {
        add("Discover new words", "Découvrir des mots", "Descubrir palabras nuevas");
        add("Done!", "Terminé !", "¡Listo!");
        add("A word only comes back if you retake the quiz.", "Un mot ne revient que si vous refaites le quiz.", "Una palabra solo vuelve si repites el quiz.");
        add("Tenses", "Temps", "Tiempos");
        add("All verbs", "Tous les verbes", "Todos los verbos");
        add("Irregular only", "Irréguliers seulement", "Solo irregulares");
        add("Home", "Accueil", "Inicio");
        add("Quiz my list", "Quiz sur ma liste", "Quiz de mi lista");
        add("No saved words yet", "Pas encore de mots", "Aún no hay palabras");
        add("10 new words a day", "10 nouveaux mots par jour", "10 palabras nuevas al día");
        add("Today", "Aujourd'hui", "Hoy");
        add("Verbs", "Verbes", "Verbos");
        add("My list", "Ma liste", "Mi lista");
        add("All your words", "Tous vos mots", "Todas tus palabras");
        add("Pick your tenses", "Choisissez vos temps", "Elige tus tiempos");
        add("Learned", "Appris", "Aprendida");
        add("Hold for a hint", "Maintenez pour un indice", "Mantén para una pista");
        add("Known", "Connu", "Dominio");
        add("Remove", "Retirer", "Quitar");
        add("Removed", "Retiré", "Quitada");
        add("You've learned all your words. Add new ones from Discover or the smart bubble.", "Vous avez appris tous vos mots. Ajoutez-en depuis Découvrir ou la bulle intelligente.", "Ya aprendiste todas tus palabras. Añade nuevas desde Descubrir o la burbuja inteligente.");
        add("Add a word", "Ajouter un mot", "Añadir una palabra");
        add("Type a word or short phrase, in your language or in", "Tapez un mot ou une courte expression, dans votre langue ou en", "Escribe una palabra o frase corta, en tu idioma o en");
        add("e.g. avocado", "ex. avocat", "p. ej. aguacate");
        add("Translate", "Traduire", "Traducir");
        add("Translating…", "Traduction…", "Traduciendo…");
        add("Couldn't translate it right now. Check your connection and try again.", "Impossible de traduire pour l'instant. Vérifiez la connexion et réessayez.", "No se pudo traducir ahora. Revisa la conexión e inténtalo de nuevo.");
        add("You can fix either side before adding.", "Vous pouvez corriger les deux côtés avant d'ajouter.", "Puedes corregir cualquiera de los dos antes de añadir.");
        add("Already in My List", "Déjà dans Ma liste", "Ya está en Mi lista");
        add("Added to My List", "Ajouté à Ma liste", "Añadida a Mi lista");
        add("No examples saved for this word yet.", "Pas encore d'exemples pour ce mot.", "Aún no hay ejemplos para esta palabra.");
        add("Get examples", "Obtenir des exemples", "Ver ejemplos");
        add("Listen", "Écouter", "Escuchar");
        add("Add", "Ajouter", "Añadir");
        add("Loading…", "Chargement…", "Cargando…");
        add("VoxFlow is now YaVoz. Same app, new name.", "VoxFlow s'appelle maintenant YaVoz. Même appli, nouveau nom.", "VoxFlow ahora se llama YaVoz. La misma app, nuevo nombre.");
        add("New: Spanish lessons — hold the smart bubble and tap Review. Quiz your saved words, discover 10 new words a day, and practise verbs by tense.",
                "Nouveau : leçons d'espagnol — maintenez la bulle intelligente et touchez Réviser. Quiz sur vos mots, 10 nouveaux mots par jour, et les verbes par temps.",
                "Nuevo: lecciones de español — mantén la burbuja inteligente y toca Repasar. Quiz de tus palabras, 10 palabras nuevas al día y verbos por tiempo.");
        add("Your word list: add words yourself, tap one to see examples, and watch each word's score fill up as you learn it.",
                "Votre liste : ajoutez vos propres mots, touchez-en un pour voir des exemples, et regardez le score de chaque mot monter.",
                "Tu lista: añade tus propias palabras, toca una para ver ejemplos y mira cómo sube el puntaje de cada palabra.");
        add("Hold the main bubble to copy your last two dictations, and undo a dictation right after it lands.",
                "Maintenez la bulle principale pour copier vos deux dernières dictées, et annulez une dictée juste après.",
                "Mantén la burbuja principal para copiar tus dos últimos dictados, y deshaz un dictado justo después.");
        add("Fixed: text sometimes pasted twice, and a false “didn't accept the text” after Improve.",
                "Corrigé : texte parfois collé deux fois, et un faux « texte refusé » après Améliorer.",
                "Arreglado: texto pegado dos veces a veces, y un falso «no aceptó el texto» después de Mejorar.");
        add("New icons, cleaner pop-ups, and recording stops when the screen turns off.",
                "Nouvelles icônes, fenêtres plus nettes, et l'enregistrement s'arrête quand l'écran s'éteint.",
                "Iconos nuevos, ventanas más limpias, y la grabación se detiene al apagar la pantalla.");
        add("left", "restants", "quedan");
        add("Round", "Manche", "Ronda");
        add("Meet", "Découvrir", "Conocer");
        add("Recognise", "Reconnaître", "Reconocer");
        add("Recall", "Retrouver", "Recordar");
        add("Say it", "Dites-le", "Dilo");
        add("Meet your new words.", "Faites connaissance avec vos nouveaux mots.", "Conoce tus palabras nuevas.");
        add("Pick what it means.", "Choisissez ce que ça veut dire.", "Elige qué significa.");
        add("Pick the Spanish.", "Choisissez l'espagnol.", "Elige el español.");
        add("Say it out loud — or type it.", "Dites-le à voix haute — ou tapez-le.", "Dilo en voz alta — o escríbelo.");
        add("I don't know", "Je ne sais pas", "No lo sé");
        add("It's", "C'est", "Es");
        add("Tap and say it", "Touchez et dites-le", "Toca y dilo");
        add("Type it", "Taper", "Escribir");
        add("Type it in", "Tapez-le en", "Escríbelo en");
        add("Checking…", "Vérification…", "Comprobando…");
        add("Listening… tap to stop", "J'écoute… touchez pour arrêter", "Escuchando… toca para parar");
        add("The microphone is busy", "Le micro est occupé", "El micrófono está ocupado");
        add("Set done!", "Série terminée !", "¡Serie terminada!");
        add("Tick the words you want to keep practising.", "Cochez les mots que vous voulez continuer à pratiquer.", "Marca las palabras que quieres seguir practicando.");
        add("Added", "Ajouté", "Añadidas");
        add("Add to My List", "Ajouter à Ma liste", "Añadir a Mi lista");
        add("Another set", "Une autre série", "Otra serie");
        add("Daily words", "Mots du jour", "Palabras del día");
        add("6 new words, 4 rounds", "6 nouveaux mots, 4 manches", "6 palabras nuevas, 4 rondas");
        add("Set done", "Série terminée", "Serie terminada");
        add("Removed from My List", "Retiré de Ma liste", "Quitada de Mi lista");
        add("Tip: hold the bubble for your last dictations and settings. Drag it to move it.", "Astuce : maintenez la bulle pour vos dernières dictées et les réglages. Glissez-la pour la déplacer.", "Consejo: mantén la burbuja para tus últimos dictados y los ajustes. Arrástrala para moverla.");
        add("Hold the smart bubble to switch modes, review your Spanish and open settings.", "Maintenez la bulle intelligente pour changer de mode, réviser votre espagnol et ouvrir les réglages.", "Mantén la burbuja inteligente para cambiar de modo, repasar tu español y abrir los ajustes.");
        add("Press and hold", "Appui long", "Mantén pulsado");
        add("Hold the writing bubble for your last dictations and settings. Drag it to move it.", "Maintenez la bulle d'écriture pour vos dernières dictées et les réglages. Glissez-la pour la déplacer.", "Mantén la burbuja de escritura para tus últimos dictados y los ajustes. Arrástrala para moverla.");
        add("Writing bubble", "Bulle d'écriture", "Burbuja de escritura");
        add("Export, restore, check", "Exporter, restaurer, vérifier", "Exportar, restaurar, revisar");
        add("Translate only: say anything, get it in the language you're learning.\nMostly translate: translates, and answers if you ask about a word.\nAssistant: quick answers to any question.", "Traduire seulement : dites n'importe quoi, obtenez-le dans la langue que vous apprenez.\nSurtout traduire : traduit, et répond si vous posez une question sur un mot.\nAssistant : des réponses rapides à toute question.", "Solo traducir: di cualquier cosa y recíbela en el idioma que aprendes.\nSobre todo traducir: traduce, y responde si preguntas por una palabra.\nAsistente: respuestas rápidas a cualquier pregunta.");
        add("Match", "Associer", "Emparejar");
        add("Link each word to its meaning.", "Reliez chaque mot à son sens.", "Une cada palabra con su significado.");
        add("Sound off", "Son coupé", "Sonido apagado");
        add("Sound on", "Son activé", "Sonido activado");
        add("Tap + to add a word to My List.", "Touchez + pour ajouter un mot à Ma liste.", "Toca + para añadir una palabra a Mi lista.");
        add("Add all", "Tout ajouter", "Añadir todas");
        add("In My List", "Dans Ma liste", "En Mi lista");
        add("Scratch to peek", "Grattez pour voir", "Rasca para ver");
        add("Hold me", "Maintenez-moi", "Mantenme");
        add("Change the bubble function", "Changer la fonction de la bulle", "Cambiar la función de la burbuja");
        add("What's your main language?", "Quelle est votre langue principale ?", "¿Cuál es tu idioma principal?");
        add("Lessons explain things in it, and it's the first language the writing bubble listens for.", "Les leçons sont expliquées dans cette langue, et c'est la première que la bulle d'écriture écoute.", "Las lecciones se explican en este idioma, y es el primero que escucha la burbuja de escritura.");
        add("Are you learning a language?", "Apprenez-vous une langue ?", "¿Estás aprendiendo un idioma?");
        add("Lessons and the smart bubble focus on this one.", "Les leçons et la bulle intelligente se concentrent sur celle-ci.", "Las lecciones y la burbuja inteligente se centran en este.");
        add("Which", "Quel", "¿Qué");
        add("Your level", "Votre niveau", "Tu nivel");
        add("Just starting", "Je débute", "Estoy empezando");
        add("Meet your bubbles", "Découvrez vos bulles", "Conoce tus burbujas");
        add("Tap the box below. Your bubbles appear next to the keyboard and we'll show you what each button does.", "Touchez la case ci-dessous. Vos bulles apparaissent à côté du clavier et on vous montre à quoi sert chaque bouton.", "Toca la casilla de abajo. Tus burbujas aparecen junto al teclado y te mostramos qué hace cada botón.");
        add("Tap here…", "Touchez ici…", "Toca aquí…");
        add("Skip the tour", "Passer la visite", "Saltar el recorrido");
        add("Start the tour", "Commencer la visite", "Empezar el recorrido");
        add("Always available", "Toujours disponible", "Siempre disponible");
        add("Other languages", "Autres langues", "Otros idiomas");
        add("Comfortable", "À l'aise", "Con soltura");
        add("Fluent", "Courant", "Fluido");
        add("A few words and phrases", "Quelques mots et phrases", "Algunas palabras y frases");
        add("Simple everyday conversations", "Conversations simples du quotidien", "Conversaciones sencillas del día a día");
        add("Most daily situations", "La plupart des situations du quotidien", "La mayoría de situaciones diarias");
        add("Natural conversations, some slips", "Conversations naturelles, quelques erreurs", "Conversaciones naturales, algún error");
        add("Almost anything, polishing details", "Presque tout, je peaufine", "Casi todo, puliendo detalles");
        add("What do you want YaVoz to understand?", "Qu'est-ce que YaVoz doit comprendre ?", "¿Qué quieres que YaVoz entienda?");
        add("AI dictation", "Dictée IA", "Dictado con IA");
        add("Talk naturally. AI writes it clean, with punctuation and no ums.", "Parlez naturellement. L'IA écrit proprement, avec la ponctuation et sans les euh.", "Habla con naturalidad. La IA lo escribe limpio, con puntuación y sin muletillas.");
        add("Tap it to polish, or say:", "Touchez pour peaufiner, ou dites :", "Tócalo para pulir, o di:");
        add("Make it more polite", "Rends-le plus poli", "Hazlo más educado");
        add("Fix my grammar", "Corrige ma grammaire", "Corrige mi gramática");
        add("Multi-use smart bubble", "Bulle intelligente multi-usage", "Burbuja inteligente multiuso");
        add("Translates, and answers word questions", "Traduit, et répond aux questions sur les mots", "Traduce, y responde dudas sobre palabras");
        add("Quick answers to anything", "Des réponses rapides à tout", "Respuestas rápidas a todo");
        add("Opens Settings", "Ouvre les réglages", "Abre los ajustes");
        add("See you at 7 at the café", "On se voit à 7 h au café", "Nos vemos a las 7 en el café");
        add("Can you send me the file?", "Tu peux m'envoyer le fichier ?", "¿Me puedes enviar el archivo?");
        add("Get it in", "Obtenez-le en", "Recíbelo en");
        add("While it listens", "Pendant qu'elle écoute", "Mientras escucha");
        add("Three buttons under the waveform", "Trois boutons sous l'onde", "Tres botones bajo la onda");
        add("Write instead of talking", "Écrire au lieu de parler", "Escribe en vez de hablar");
        add("Your daily practice", "Votre pratique du jour", "Tu práctica diaria");
        add("Translate, Mostly translate or Assistant", "Traduire, Surtout traduire ou Assistant", "Traducir, Sobre todo traducir o Asistente");
        add("Now try it: tap the mic and talk.", "Essayez : touchez le micro et parlez.", "Pruébalo: toca el micrófono y habla.");
        add("Learning", "J'apprends", "Aprendo");
        add("Beginner", "Débutant", "Principiante");
        add("Elementary", "Élémentaire", "Básico");
        add("Intermediate", "Intermédiaire", "Intermedio");
        add("Upper intermediate", "Intermédiaire avancé", "Intermedio alto");
        add("Advanced", "Avancé", "Avanzado");
        add("I get by", "Je me débrouille", "Me defiendo");
        add("Pretty good", "Assez bien", "Bastante bien");
        add("Not right now", "Pas maintenant", "Ahora no");
        add("Which languages will you speak to YaVoz?", "Quelles langues allez-vous parler à YaVoz ?", "¿Qué idiomas le hablarás a YaVoz?");
        add("The writing bubble only listens for these, so it doesn't mishear.", "La bulle d'écriture n'écoute que celles-ci, pour ne pas mal entendre.", "La burbuja de escritura solo escucha estos, así no se equivoca.");
        add("main", "principale", "principal");
        add("learning", "apprentissage", "aprendiendo");
        add("Change any of this later in settings.", "Vous pourrez tout changer dans les réglages.", "Puedes cambiar todo después en los ajustes.");
        add("You speak", "Vous parlez", "Hablas");
        add("Writing bubble translates to", "La bulle d'écriture traduit vers", "La burbuja de escritura traduce a");
        add("Translate button in the writing bubble", "Bouton de traduction dans la bulle d'écriture", "Botón de traducir en la burbuja de escritura");
        add("You can switch it off later under Features.", "Vous pourrez le désactiver dans Fonctions.", "Puedes desactivarlo después en Funciones.");
        add("Continue setup", "Continuer", "Continuar");
        add("Setup takes about two minutes: your languages, two permissions, one switch, and a free key. You can change everything later.", "La configuration prend environ deux minutes : vos langues, deux autorisations, un interrupteur et une clé gratuite. Tout se change plus tard.", "La configuración toma unos dos minutos: tus idiomas, dos permisos, un interruptor y una clave gratis. Puedes cambiar todo después.");
        add("Colombia", "Colombie", "Colombia");
        add("Mexico", "Mexique", "México");
        add("Spain", "Espagne", "España");
        add("neutral", "neutre", "neutro");
        add("Your writing bubble", "Votre bulle d'écriture", "Tu burbuja de escritura");
        add("It shows up whenever you're typing.", "Elle apparaît dès que vous écrivez.", "Aparece cada vez que escribes.");
        add("Fixes and polishes your text", "Corrige et peaufine votre texte", "Corrige y pule tu texto");
        add("Into another language", "Dans une autre langue", "A otro idioma");
        add("Dictate", "Dicter", "Dictar");
        add("Talk instead of typing", "Parlez au lieu de taper", "Habla en vez de escribir");
        add("Your smart bubble", "Votre bulle intelligente", "Tu burbuja inteligente");
        add("Always waiting at the edge of your screen.", "Toujours prête au bord de l'écran.", "Siempre lista en el borde de la pantalla.");
        add("Tap and talk", "Touchez et parlez", "Toca y habla");
        add("Say anything, get it in", "Dites n'importe quoi, obtenez-le en", "Di cualquier cosa y recíbela en");
        add("Ask any quick question", "Posez une question rapide", "Haz cualquier pregunta rápida");
        add("Ask “how do you say… in", "Demandez « comment dit-on… en", "Pregunta «¿cómo se dice… en");
        add("or any quick question", "ou toute question rapide", "o cualquier pregunta rápida");
        add("Three modes. Its face shows which one is on.", "Trois modes. Son visage montre lequel est actif.", "Tres modos. Su cara muestra cuál está activo.");
        add("Translates, and answers questions about words", "Traduit, et répond aux questions sur les mots", "Traduce, y responde preguntas sobre palabras");
        add("Quick answers to any question", "Des réponses rapides à toute question", "Respuestas rápidas a cualquier pregunta");
        add("A faster way to speak.", "Une façon plus rapide de parler.", "Una forma más rápida de hablar.");
        add("The setup takes 2 minutes.", "La configuration prend 2 minutes.", "La configuración toma 2 minutos.");
        add("Type your question", "Tapez votre question", "Escribe tu pregunta");
        add("e.g. how do you say “I'm running late”?", "ex. comment dit-on « je suis en retard » ?", "p. ej. ¿cómo se dice “voy tarde”?");
        add("Ask", "Demander", "Preguntar");
        add("Hide learned words", "Masquer les mots appris", "Ocultar palabras aprendidas");
        add("Continue", "Continuer", "Continuar");
        add("Keep going", "Continuer", "Seguir");
        add("6 new words", "6 nouveaux mots", "6 palabras nuevas");
        add("4 rounds · about 5 minutes", "4 manches · environ 5 minutes", "4 rondas · unos 5 minutos");
        add("Done today", "Fait aujourd'hui", "Hecho hoy");
        add("known", "connus", "dominadas");
        add("Start quiz", "Commencer le quiz", "Empezar el quiz");
        add("Practise", "S'entraîner", "Practicar");
        add("Newest", "Le plus récent", "Lo más nuevo");
        add("Add your first word", "Ajoutez votre premier mot", "Añade tu primera palabra");
        add("Type it in either language", "Tapez-le dans l'une ou l'autre langue", "Escríbela en cualquiera de los dos idiomas");
        add("from your speaking", "de vos phrases parlées", "de lo que dijiste");
        add("days in a row", "jours d'affilée", "días seguidos");
        add("Perfect set!", "Série parfaite !", "¡Serie perfecta!");
        add("Mode", "Mode", "Modo");
        add("End", "Terminer", "Terminar");
        add("End this lesson?", "Terminer cette leçon ?", "¿Terminar esta lección?");
        add("Today's words will start again from round 1. Words you added to My List stay.", "Les mots du jour recommenceront à la manche 1. Les mots ajoutés à Ma liste restent.", "Las palabras de hoy empezarán de nuevo en la ronda 1. Las que añadiste a Mi lista se quedan.");
        add("Your score for this session won't be kept.", "Le score de cette séance ne sera pas gardé.", "El puntaje de esta sesión no se guardará.");
        add("Retake", "Refaire", "Repetir");
        add("Which tenses?", "Quels temps ?", "¿Qué tiempos?");
        add("Pick one or more.", "Choisissez-en un ou plusieurs.", "Elige uno o varios.");
        add("Start", "Commencer", "Empezar");
        add("Preparing your questions…", "Préparation de vos questions…", "Preparando tus preguntas…");
        add("Couldn't get questions right now. Check your connection and try again.", "Impossible d'obtenir les questions. Vérifiez la connexion et réessayez.", "No se pudieron obtener las preguntas. Revisa la conexión e inténtalo de nuevo.");
        add("Example", "Exemple", "Ejemplo");
        add("Score", "Score", "Puntos");
        add("e.g. I speak", "je parle", "hablo");
        add("e.g. I'm speaking", "je suis en train de parler", "estoy hablando");
        add("e.g. I spoke", "j'ai parlé (fini)", "hablé");
        add("e.g. I used to speak / was speaking", "je parlais", "hablaba");
        add("e.g. I have spoken", "j'ai parlé", "he hablado");
        add("e.g. I had spoken", "j'avais parlé", "había hablado");
        add("e.g. I'm going to speak", "je vais parler", "voy a hablar");
        add("e.g. I will speak", "je parlerai", "hablaré");
        add("e.g. I would speak", "je parlerais", "hablaría");
        add("e.g. Speak!", "Parle !", "¡Habla!");
        add("e.g. …that I speak", "…que je parle", "…que hable");
        add("e.g. …if I spoke", "…si je parlais", "…si hablara");
        add("Add to my list", "Ajouter à ma liste", "Añadir a mi lista");
        add("Today's words", "Les mots du jour", "Las palabras de hoy");
        add("Quiz yourself on them, or get 10 more.", "Testez-vous dessus, ou prenez-en 10 de plus.", "Ponte a prueba con ellas, o toma 10 más.");
        add("Quiz these words", "Quiz sur ces mots", "Quiz con estas palabras");
        add("Discover", "Découvrir", "Descubrir");
        add("Grammar", "Grammaire", "Gramática");
        add("New", "Nouveau", "Nuevo");
        add("Yours", "À vous", "Tuya");
        add("That's today's 10 words.", "Voilà les 10 mots du jour.", "Esas son las 10 palabras de hoy.");
        add("Come back tomorrow for a new pack, or get 10 more now.", "Revenez demain pour un nouveau lot, ou prenez-en 10 de plus maintenant.", "Vuelve mañana por un nuevo paquete, o toma 10 más ahora.");
        add("10 more words", "10 mots de plus", "10 palabras más");
        add("I know this", "Je connais", "Ya la sé");
        add("Skip", "Passer", "Saltar");
        add("Keep", "Garder", "Guardar");
        add("Preparing your words…", "Préparation de vos mots…", "Preparando tus palabras…");
        add("Couldn't get new words right now. Check your connection and try again.", "Impossible d'obtenir de nouveaux mots. Vérifiez la connexion et réessayez.", "No se pudieron obtener palabras nuevas. Revisa la conexión e inténtalo de nuevo.");
        add("Try again", "Réessayer", "Reintentar");
        add("Preparing today's lesson…", "Préparation de la leçon du jour…", "Preparando la lección de hoy…");
        add("Couldn't get the lesson right now. Check your connection and try again.", "Impossible d'obtenir la leçon. Vérifiez la connexion et réessayez.", "No se pudo obtener la lección. Revisa la conexión e inténtalo de nuevo.");
        add("Today's lesson", "Leçon du jour", "Lección de hoy");
        add("Practice", "Pratique", "Práctica");
        add("Your mistakes", "Vos erreurs", "Tus errores");
        add("When you speak Spanish to the smart bubble and get the grammar wrong, the fix shows up here.", "Quand vous parlez espagnol à la bulle et faites une faute de grammaire, la correction apparaît ici.", "Cuando le hablas en español a la burbuja y te equivocas en la gramática, la corrección aparece aquí.");
        add("Choose a topic", "Choisir un sujet", "Elegir un tema");
        add("New lesson", "Nouvelle leçon", "Nueva lección");
        add("My level", "Mon niveau", "Mi nivel");
        add("Quiz mix", "Mélange du quiz", "Mezcla del quiz");
        add("Only mine", "Que les miens", "Solo las mías");
        add("mine", "les miens", "mías");
        add("Tip: long-press the bubble for your last dictations and settings. Drag it to move it.",
                "Astuce : appui long sur la bulle pour vos dernières dictées et les réglages. Glissez-la pour la déplacer.",
                "Consejo: mantén pulsada la burbuja para ver tus últimos dictados y los ajustes. Arrástrala para moverla.");
        add("Undo", "Annuler", "Deshacer");
        add("Last dictations", "Dernières dictées", "Últimos dictados");
        add("Nothing yet", "Rien pour l'instant", "Nada todavía");
        add("word", "mot", "palabra");
        add("words", "mots", "palabras");
        add("Check my words", "Vérifier mes mots", "Revisar mis palabras");
        add("Checking your words…", "Vérification de vos mots…", "Revisando tus palabras…");
        add("No mistakes found", "Aucune erreur trouvée", "No se encontraron errores");
        add("words fixed", "mots corrigés", "palabras corregidas");
        add("Couldn't check right now", "Vérification impossible pour l'instant", "No se pudo revisar ahora");
        add("Restore from backup", "Restaurer la sauvegarde", "Restaurar copia");
        add("Your words are also saved to Downloads/VoxFlow, so they survive uninstalling.", "Vos mots sont aussi enregistrés dans Téléchargements/VoxFlow, ils survivent à une désinstallation.", "Tus palabras también se guardan en Descargas/VoxFlow, así sobreviven si desinstalas.");
        add("Nothing new in that file", "Rien de nouveau dans ce fichier", "Nada nuevo en ese archivo");
        add("words restored", "mots restaurés", "palabras restauradas");
        add("Couldn't read that file", "Impossible de lire ce fichier", "No se pudo leer ese archivo");
        add("Show less", "Moins souvent", "Mostrar menos");
        add("Delete", "Supprimer", "Borrar");
        add("Meaning", "Sens", "Significado");
        add("Examples", "Exemples", "Ejemplos");
        add("Lessons", "Leçons", "Lecciones");
        add("My language", "Ma langue", "Mi idioma");
        add("I'm learning", "J'apprends", "Estoy aprendiendo");
        add("Lessons use one pair: your language and the one you're learning. Answers come the way locals say it, with the neutral version underneath.",
                "Les leçons utilisent une paire : votre langue et celle que vous apprenez. Les réponses arrivent comme les gens du coin le disent, avec la version neutre en dessous.",
                "Las lecciones usan un par: tu idioma y el que estás aprendiendo. Las respuestas llegan como lo dicen los locales, con la versión neutra debajo.");
        add("Close", "Fermer", "Cerrar");
        add("Do not save", "Ne pas garder", "No guardar");
        add("Don't show again", "Ne plus montrer", "No mostrar más");
        add("Review", "Réviser", "Repasar");
        add("Spanish", "espagnol", "español");
        add("French", "français", "francés");
        add("English", "anglais", "inglés");
        add("Quiz", "Quiz", "Quiz");
        add("List", "Liste", "Lista");
        add("Say it in", "Dites-le en", "Dilo en");
        add("What does it mean?", "Ça veut dire quoi ?", "¿Qué significa?");
        add("Tap to reveal", "Touchez pour révéler", "Toca para ver");
        add("Neutral", "Neutre", "Neutro");
        add("Next", "Suivant", "Siguiente");
        add("You said", "Vous avez dit", "Dijiste");
        add("Shuffle", "Mélanger", "Mezclar");
        add("Settings", "Réglages", "Ajustes");
        add("No saved words yet. Tap the smart bubble and ask “how do you say … in Spanish?” — every answer is saved here.",
                "Aucun mot enregistré. Touchez la bulle et demandez « comment dit-on … en espagnol ? » — chaque réponse est gardée ici.",
                "Aún no hay palabras guardadas. Toca la burbuja y pregunta “¿cómo se dice … en inglés?” — cada respuesta se guarda aquí.");
        add("New: the smart bubble 😊 — tap it and ask “how do you say … in Spanish?” or any quick question. Turn it on under Features.",
                "Nouveau : la bulle intelligente 😊 — touchez-la et demandez « comment dit-on … en espagnol ? » ou toute question rapide. Activez-la dans Fonctions.",
                "Nuevo: la burbuja inteligente 😊 — tócala y pregunta “¿cómo se dice … en inglés?” o cualquier pregunta rápida. Actívala en Funciones.");
        add("Features: switch dictation, translation, text improvement and the smart bubble on or off — settings only show what you use.",
                "Fonctions : activez ou non la dictée, la traduction, l'amélioration du texte et la bulle intelligente — les réglages n'affichent que ce que vous utilisez.",
                "Funciones: activa o desactiva dictado, traducción, mejorar texto y la burbuja inteligente — los ajustes solo muestran lo que usas.");
        add("Separate lists for the languages you speak and the ones you translate to, with regional versions.",
                "Des listes séparées pour les langues que vous parlez et celles vers lesquelles vous traduisez, avec les versions régionales.",
                "Listas separadas para los idiomas que hablas y a los que traduces, con versiones regionales.");
        add("A copy button after each dictation, music pauses while you talk, and no more made-up “thank you” at the end.",
                "Un bouton copier après chaque dictée, la musique se met en pause quand vous parlez, et plus de « merci » inventé à la fin.",
                "Un botón de copiar tras cada dictado, la música se pausa mientras hablas y ya no aparece un “gracias” inventado al final.");
        add("Works in more places (like Instagram in Chrome), a new icon, and a cleaner settings screen.",
                "Fonctionne à plus d'endroits (comme Instagram dans Chrome), une nouvelle icône et des réglages plus clairs.",
                "Funciona en más sitios (como Instagram en Chrome), un ícono nuevo y unos ajustes más limpios.");
        add("Add a language", "Ajouter une langue", "Añadir un idioma");
        add("Translate only", "Traduire seulement", "Solo traducir");
        add("Mostly translate", "Surtout traduire", "Sobre todo traducir");
        add("Assistant", "Assistant", "Asistente");
        add("Export", "Exporter", "Exportar");
        add("What I said", "Ce que j'ai dit", "Lo que dije");
        add("Neutral version", "Version neutre", "Versión neutra");
        add("Saved to Downloads", "Enregistré dans Téléchargements", "Guardado en Descargas");
        add("Tap one to see examples · long-press to copy", "Touchez pour voir les exemples · appui long pour copier", "Toca para ver ejemplos · mantén pulsado para copiar");
        add("Couldn't export", "Export impossible", "No se pudo exportar");
        add("Other", "Autre", "Otro");
        add("Languages I speak", "Langues que je parle", "Idiomas que hablo");
        add("Translate to", "Traduire vers", "Traducir a");
        add("The translate button offers these languages first. Every other language stays one tap away under “Other”.",
                "Le bouton de traduction propose d'abord ces langues. Toutes les autres restent à un geste, sous « Autre ».",
                "El botón de traducir ofrece primero estos idiomas. Los demás siguen a un toque en “Otro”.");
        add("Dictation", "Dictée", "Dictado");
        add("Translation", "Traduction", "Traducción");
        add("Text improvement", "Amélioration du texte", "Mejorar texto");
        add("Languages", "Langues", "Idiomas");
        add("The languages you speak — YaVoz follows you between them, and translates between them",
                "Les langues que vous parlez — YaVoz vous suit de l'une à l'autre et traduit entre elles",
                "Los idiomas que hablas — YaVoz te sigue entre ellos y traduce entre ellos");
        add("Translate into", "Traduire en", "Traducir a");
        add("The translate button offers these languages first. Every other language stays one tap away under “More languages”.",
                "Le bouton de traduction propose d'abord ces langues. Toutes les autres restent à un geste, sous « Plus de langues ».",
                "El botón de traducir ofrece primero estos idiomas. Los demás siguen a un toque en “Más idiomas”.");
        add("Features", "Fonctions", "Funciones");
        add("Switch off what you don't use — its button and settings disappear", "Désactivez ce que vous n'utilisez pas — le bouton et ses réglages disparaissent", "Apaga lo que no usas — su botón y sus ajustes desaparecen");
        add("🎙️  Dictation", "🎙️  Dictée", "🎙️  Dictado");
        add("🌐  Translation", "🌐  Traduction", "🌐  Traducción");
        add("✨  Text improvement", "✨  Amélioration du texte", "✨  Mejorar texto");
        add("😊  Smart bubble", "😊  Bulle intelligente", "😊  Burbuja inteligente");
        add("Smart bubble", "Bulle intelligente", "Burbuja inteligente");
        add("What the bubble does", "Ce que fait la bulle", "Qué hace la burbuja");
        add("🌐 Translate only", "🌐 Traduire seulement", "🌐 Solo traducir");
        add("😊 Mostly translate", "😊 Surtout traduire", "😊 Sobre todo traducir");
        add("✨ Ask anything", "✨ Tout demander", "✨ Preguntar lo que sea");
        add("Only translates — whatever you say gets translated, no questions answered.", "Traduit seulement — tout ce que vous dites est traduit, aucune question n'est répondue.", "Solo traduce — todo lo que digas se traduce, no responde preguntas.");
        add("A quick assistant for anything, and still a great translator.", "Un assistant rapide pour tout, et toujours un bon traducteur.", "Un asistente rápido para todo, y sigue siendo un gran traductor.");
        add("Translation first, and quick answers when you ask something else.", "La traduction d'abord, et des réponses rapides pour le reste.", "Primero traducción, y respuestas rápidas cuando preguntas otra cosa.");
        add("Pause music and videos while I talk", "Mettre en pause musique et vidéos quand je parle", "Pausar música y videos mientras hablo");
        add("YouTube, Spotify and others pause while you record, then carry on.", "YouTube, Spotify et autres se mettent en pause pendant l'enregistrement, puis reprennent.", "YouTube, Spotify y otros se pausan mientras grabas y luego siguen.");
        add("Language I'm learning", "Langue que j'apprends", "Idioma que estoy aprendiendo");
        add("Answers come the way locals say it, with the neutral version underneath.",
                "Les réponses arrivent comme les gens du coin le disent, avec la version standard en dessous.",
                "Las respuestas llegan como lo dicen los locales, con la versión neutra debajo.");
        add("Neutral Spanish", "Espagnol neutre", "Español neutro");
        add("Standard French", "Français standard", "Francés estándar");
        add("Standard", "Standard", "Estándar");
        add("Instant translator", "Traducteur instantané", "Traductor instantáneo");
        add("A small bubble that's always there: tap, ask, get the answer", "Une petite bulle toujours là : touchez, demandez, obtenez la réponse", "Una burbuja pequeña siempre presente: toca, pregunta y obtén la respuesta");
        add("Always-on ask bubble", "Bulle de questions toujours visible", "Burbuja de preguntas siempre visible");
        add("Half-hidden at the edge of the screen. Ask “how do you say judgment in Spanish?” or any quick question. Drag it to move it.",
                "À moitié cachée au bord de l'écran. Demandez « comment dit-on jugement en espagnol ? » ou toute question rapide. Glissez-la pour la déplacer.",
                "Medio escondida en el borde de la pantalla. Pregunta \"¿cómo se dice judgment en español?\" o cualquier pregunta rápida. Arrástrala para moverla.");
        add("📚 My translations", "📚 Mes traductions", "📚 Mis traducciones");
        add("My translations", "Mes traductions", "Mis traducciones");
        add("Nothing yet. Turn on the ask bubble, tap it and ask “how do you say… in Spanish?”",
                "Rien pour l'instant. Activez la bulle, touchez-la et demandez « comment dit-on… en espagnol ? »",
                "Nada todavía. Activa la burbuja, tócala y pregunta \"¿cómo se dice… en inglés?\"");
        add("Tap one to see examples · long-press to delete", "Touchez pour voir les exemples · appui long pour supprimer", "Toca para ver ejemplos · mantén pulsado para borrar");
        add("Clear all", "Tout effacer", "Borrar todo");
        add("Delete every saved translation?", "Supprimer toutes les traductions enregistrées ?", "¿Borrar todas las traducciones guardadas?");
        add("Listening…", "J'écoute…", "Escuchando…");
        add("Tap to close", "Touchez pour fermer", "Toca para cerrar");
        add("Copied", "Copié", "Copiado");
        add("FreeFlow Bubble is now VoxFlow 1.00 🎉 Same app, new name — your settings stay.",
                "FreeFlow Bubble devient VoxFlow 1.00 🎉 Même appli, nouveau nom — vos réglages restent.",
                "FreeFlow Bubble ahora es VoxFlow 1.00 🎉 Misma app, nuevo nombre — tus ajustes se mantienen.");
        add("Share with a friend: the button at the top sends them a simple download page.",
                "Partager avec un ami : le bouton en haut leur envoie une page de téléchargement simple.",
                "Compartir con un amigo: el botón de arriba les envía una página de descarga sencilla.");
        add("Updates show their size and a progress bar, and the reminder only pops up every 3 days.",
                "Les mises à jour affichent leur taille et une barre de progression, et le rappel n'apparaît que tous les 3 jours.",
                "Las actualizaciones muestran su tamaño y una barra de progreso, y el recordatorio solo aparece cada 3 días.");
        add("The bubble now checks it really appeared, and puts itself back if Android hid it.",
                "La bulle vérifie maintenant qu'elle est bien apparue, et se remet en place si Android l'a cachée.",
                "La burbuja ahora comprueba que apareció de verdad, y vuelve a ponerse si Android la ocultó.");
        add("Share with a friend", "Partager avec un ami", "Compartir con un amigo");
        add("Try YaVoz — talk instead of typing, in any app. Free. Get it here:",
                "Essaie YaVoz — parle au lieu de taper, dans n'importe quelle appli. Gratuit. C'est ici :",
                "Prueba YaVoz — habla en vez de escribir, en cualquier app. Gratis. Consíguela aquí:");
        add("Couldn't open sharing", "Impossible d'ouvrir le partage", "No se pudo abrir compartir");
        add("If the update fails", "Si la mise à jour échoue", "Si la actualización falla");
        add("The update failed", "La mise à jour a échoué", "La actualización falló");
        add("Then come back and tap Install again.", "Puis revenez et touchez Installer à nouveau.", "Luego vuelve y toca Instalar de nuevo.");
        add("Make sure YaVoz is allowed to install apps: Settings → Apps → YaVoz → Install unknown apps → On.",
                "Vérifiez que YaVoz peut installer des applis : Paramètres → Applications → YaVoz → Installer des applis inconnues → Activé.",
                "Asegúrate de que YaVoz pueda instalar apps: Ajustes → Aplicaciones → YaVoz → Instalar apps desconocidas → Activado.");
        add("If Google Play Protect warns you, tap \"More details\" → \"Install anyway\".",
                "Si Google Play Protect vous avertit, touchez « Plus de détails » → « Installer quand même ».",
                "Si Google Play Protect te avisa, toca \"Más detalles\" → \"Instalar de todos modos\".");
        add("Turn off Auto Blocker for a moment: Settings → Security and privacy → Auto Blocker → Off. Install, then turn it back on.",
                "Désactivez un instant le Blocage automatique : Paramètres → Sécurité et confidentialité → Blocage automatique → Désactivé. Installez, puis réactivez-le.",
                "Desactiva un momento el Bloqueador automático: Ajustes → Seguridad y privacidad → Bloqueador automático → Desactivado. Instala y vuelve a activarlo.");
        add("If a security scan appears, wait for it to finish and tap \"Install anyway\".",
                "Si une analyse de sécurité apparaît, attendez la fin et touchez « Installer quand même ».",
                "Si aparece un análisis de seguridad, espera a que termine y toca \"Instalar de todos modos\".");
        add("If Advanced Protection is on, it blocks outside installs: Settings → Security and privacy → Advanced Protection.",
                "Si la Protection avancée est activée, elle bloque les installations externes : Paramètres → Sécurité et confidentialité → Protection avancée.",
                "Si la Protección avanzada está activada, bloquea instalaciones externas: Ajustes → Seguridad y privacidad → Protección avanzada.");
        add("Turn off Pure mode for a moment: Settings → System & updates → Pure mode → Off.",
                "Désactivez un instant le Mode pur : Paramètres → Système et mises à jour → Mode pur → Désactivé.",
                "Desactiva un momento el Modo puro: Ajustes → Sistema y actualizaciones → Modo puro → Desactivado.");
        add("Turn off Security/Pure mode for a moment: Settings → Security → More settings.",
                "Désactivez un instant le mode Sécurité/Pur : Paramètres → Sécurité → Plus de paramètres.",
                "Desactiva un momento el modo Seguridad/Puro: Ajustes → Seguridad → Más ajustes.");
        add("If a \"risky app\" warning appears, tap \"Install anyway\".",
                "Si un avertissement « appli à risque » apparaît, touchez « Installer quand même ».",
                "Si aparece un aviso de \"app riesgosa\", toca \"Instalar de todos modos\".");
        add("Support", "Soutenir", "Apoyar");
        add("Brighter switches in settings, and the buttons at the bottom are no longer squished.",
                "Des interrupteurs plus visibles dans les réglages, et les boutons du bas ne sont plus écrasés.",
                "Interruptores más visibles en los ajustes, y los botones de abajo ya no se ven aplastados.");
        add("This update came straight through the app — no download needed. ✓",
                "Cette mise à jour est arrivée directement par l'appli — rien à télécharger. ✓",
                "Esta actualización llegó directo por la app — sin descargas. ✓");
        add("YaVoz update ready", "Mise à jour YaVoz prête", "Actualización de YaVoz lista");
        add("Update", "Mettre à jour", "Actualizar");
        add("Later", "Plus tard", "Más tarde");
        add("Check for updates", "Rechercher des mises à jour", "Buscar actualizaciones");
        add("You're up to date", "Vous êtes à jour", "Estás al día");
        add("Update blocked", "Mise à jour bloquée", "Actualización bloqueada");
        add("Samsung's Auto Blocker stops updates from outside the Play Store. Turn it off for a moment, then come back and tap Install again. You can turn it back on afterwards.",
                "Le Blocage automatique de Samsung empêche les mises à jour hors Play Store. Désactivez-le un instant, puis revenez et touchez Installer. Vous pourrez le réactiver ensuite.",
                "El Bloqueador automático de Samsung impide actualizaciones fuera de Play Store. Desactívalo un momento, luego vuelve y toca Instalar. Después puedes volver a activarlo.");
        add("Android didn't allow the update. Check that YaVoz is allowed to install apps, then try again.",
                "Android n'a pas autorisé la mise à jour. Vérifiez que YaVoz peut installer des applis, puis réessayez.",
                "Android no permitió la actualización. Revisa que YaVoz pueda instalar apps e inténtalo de nuevo.");
        add("Open Auto Blocker", "Ouvrir le Blocage automatique", "Abrir Bloqueador automático");
        add("YaVoz report", "Rapport YaVoz", "Reporte YaVoz");
        add("Add report tile", "Ajouter la tuile rapport", "Agregar mosaico de reporte");
        add("Added — pull down your quick settings to find it", "Ajoutée — ouvrez les réglages rapides pour la trouver", "Agregado — baja los ajustes rápidos para encontrarlo");
        add("Not added", "Non ajoutée", "No agregado");
        add("Pull down quick settings → ✏️ edit → drag “YaVoz report” into your tiles",
                "Ouvrez les réglages rapides → ✏️ modifier → glissez « Rapport YaVoz » dans vos tuiles",
                "Baja los ajustes rápidos → ✏️ editar → arrastra «Reporte YaVoz» a tus mosaicos");
        add("Bubble not showing? Pull down quick settings and tap “YaVoz report” right away — add it from Advanced → Diagnostics.",
                "La bulle n'apparaît pas ? Ouvrez les réglages rapides et touchez « Rapport YaVoz » tout de suite — ajoutez-la depuis Avancé → Diagnostic.",
                "¿No aparece la burbuja? Baja los ajustes rápidos y toca «Reporte YaVoz» enseguida — agrégalo desde Avanzado → Diagnóstico.");
        add("Updates now show at the top of your screen, with Update or Later.",
                "Les mises à jour s'affichent maintenant en haut de l'écran, avec Mettre à jour ou Plus tard.",
                "Las actualizaciones ahora aparecen arriba en la pantalla, con Actualizar o Más tarde.");
        add("Bubblegum hearts", "Bubblegum hearts", "Bubblegum hearts");
        add("Pink, cute and over the top — hearts fly while you talk", "Rose, mignon et exagéré — des cœurs s'envolent quand vous parlez", "Rosa, tierno y exagerado — vuelan corazones mientras hablas");
        add("Full-screen effects", "Effets plein écran", "Efectos a pantalla completa");
        add("Code rain covers the whole screen while you talk. Off: only around the bubble.",
                "La pluie de code couvre tout l'écran quand vous parlez. Désactivé : seulement autour de la bulle.",
                "La lluvia de código cubre toda la pantalla mientras hablas. Desactivado: solo alrededor de la burbuja.");
        add("Sonar pulses across the whole screen and locks onto targets while you talk. Off: no effect.",
                "Le sonar balaie tout l'écran et verrouille des cibles quand vous parlez. Désactivé : aucun effet.",
                "El sonar recorre toda la pantalla y fija objetivos mientras hablas. Desactivado: sin efecto.");
        add("Hearts fly across the whole screen while you talk. Off: only around the bubble.",
                "Les cœurs s'envolent sur tout l'écran quand vous parlez. Désactivé : seulement autour de la bulle.",
                "Los corazones vuelan por toda la pantalla mientras hablas. Desactivado: solo alrededor de la burbuja.");
        add("The effect covers the whole screen while you talk. Off: only around the bubble.",
                "L'effet couvre tout l'écran quand vous parlez. Désactivé : seulement autour de la bulle.",
                "El efecto cubre toda la pantalla mientras hablas. Desactivado: solo alrededor de la burbuja.");
        add("Bubblegum hearts and Matrix code rain cover the whole screen while you talk. Off: only around the bubble.",
                "Les cœurs Bubblegum et la pluie de code Matrix couvrent tout l'écran quand vous parlez. Désactivé : seulement autour de la bulle.",
                "Los corazones de Bubblegum y la lluvia de código de Matrix cubren toda la pantalla mientras hablas. Desactivado: solo alrededor de la burbuja.");
        add("New theme: Bubblegum hearts — the bubble dances and hearts fly while you talk.",
                "Nouveau thème : Bubblegum hearts — la bulle danse et des cœurs s'envolent quand vous parlez.",
                "Nuevo tema: Bubblegum hearts — la burbuja baila y vuelan corazones mientras hablas.");
        add("Updates now arrive inside the app: tap Install when one shows up.",
                "Les mises à jour arrivent maintenant dans l'appli : touchez Installer quand l'une apparaît.",
                "Las actualizaciones ahora llegan dentro de la app: toca Instalar cuando aparezca una.");
        add("Update available", "Mise à jour disponible", "Actualización disponible");
        add("Install takes a few seconds — your settings stay", "L'installation prend quelques secondes — vos réglages restent", "La instalación tarda unos segundos — tus ajustes se mantienen");
        add("Install", "Installer", "Instalar");
        add("Allow YaVoz, then come back and tap Install again", "Autorisez YaVoz, puis revenez et touchez Installer à nouveau", "Permite YaVoz, luego vuelve y toca Instalar otra vez");
        add("Downloading…", "Téléchargement…", "Descargando…");
        add("Couldn't download the update — check your connection and try again", "Impossible de télécharger la mise à jour — vérifiez votre connexion et réessayez", "No se pudo descargar la actualización — revisa tu conexión e inténtalo de nuevo");
        add("Samsung: if the update is blocked, turn off Auto Blocker for a moment (Settings → Security and privacy → Auto Blocker).",
                "Samsung : si la mise à jour est bloquée, désactivez un instant le Blocage automatique (Paramètres → Sécurité et confidentialité → Blocage automatique).",
                "Samsung: si la actualización se bloquea, desactiva un momento el Bloqueador automático (Ajustes → Seguridad y privacidad → Bloqueador automático).");
        add("Update blocked. On Samsung, turn off Auto Blocker for a moment (Settings → Security and privacy → Auto Blocker) and try again.",
                "Mise à jour bloquée. Sur Samsung, désactivez un instant le Blocage automatique (Paramètres → Sécurité et confidentialité → Blocage automatique) et réessayez.",
                "Actualización bloqueada. En Samsung, desactiva un momento el Bloqueador automático (Ajustes → Seguridad y privacidad → Bloqueador automático) e inténtalo de nuevo.");
        add("Update cancelled", "Mise à jour annulée", "Actualización cancelada");
        add("Updates", "Mises à jour", "Actualizaciones");
        add("YaVoz update available", "Mise à jour de YaVoz disponible", "Actualización de YaVoz disponible");
        add("Tap to install it", "Touchez pour l'installer", "Toca para instalarla");
        add("New theme: Arc reactor — rings that spin up while you talk. Themes are now on the main settings screen.",
                "Nouveau thème : Arc reactor — des anneaux qui s'accélèrent quand vous parlez. Les thèmes sont maintenant sur l'écran principal des réglages.",
                "Nuevo tema: Arc reactor — anillos que giran más rápido mientras hablas. Los temas ahora están en la pantalla principal de ajustes.");
        add("Techy HUD — the rings spin up while you talk",
                "HUD techno — les anneaux s'accélèrent quand vous parlez",
                "HUD tecnológico — los anillos aceleran mientras hablas");
        add("Something not working? Tap “Report a bug” at the bottom of the settings — it opens an email with the details filled in.",
                "Un souci ? Touchez « Signaler un bug » en bas des réglages — un email s'ouvre avec les détails déjà remplis.",
                "¿Algo no funciona? Toca «Reportar un error» abajo en los ajustes — se abre un correo con los detalles ya puestos.");
        add("Report a bug", "Signaler un bug", "Reportar un error");
        add("What happened? (what you did, what you expected, which app you were in)",
                "Que s'est-il passé ? (ce que vous avez fait, ce que vous attendiez, dans quelle appli)",
                "¿Qué pasó? (qué hiciste, qué esperabas, en qué app estabas)");
        add("No email app found — the report is copied. Paste it in a message to ",
                "Aucune appli d'email trouvée — le rapport est copié. Collez-le dans un message à ",
                "No se encontró app de correo — el reporte está copiado. Pégalo en un mensaje a ");
        add("Improve", "Améliorer", "Mejorar");
        add("Translate", "Traduire", "Traducir");
        add("Talk", "Parler", "Hablar");
        add("More languages", "Plus de langues", "Más idiomas");
        add("More info", "Plus d'infos", "Más información");
        add("Done", "OK", "Listo");
        add("Yes, add translation", "Oui, ajouter la traduction", "Sí, agregar traducción");
        add("Turn on YaVoz in your phone's Accessibility settings, then come back here.",
                "Activez YaVoz dans les réglages d'accessibilité de votre téléphone, puis revenez ici.",
                "Activa YaVoz en los ajustes de accesibilidad de tu teléfono y luego vuelve aquí.");
        add("Buy me a coffee", "M'offrir un café", "Invítame un café");
        add("Tip: long-press the bubble to open its settings. Drag it to move it.",
                "Astuce : appuyez longuement sur la bulle pour ouvrir ses réglages. Faites-la glisser pour la déplacer.",
                "Consejo: mantén pulsada la burbuja para abrir sus ajustes. Arrástrala para moverla.");
        add("Support YaVoz", "Soutenir YaVoz", "Apoyar YaVoz");
        add("Share YaVoz", "Partager YaVoz", "Compartir YaVoz");
        add("Know someone who'd like it? Send them the download page.", "Quelqu'un que ça pourrait aider ? Envoie-lui la page de téléchargement.", "¿Conoces a alguien a quien le gustaría? Envíale la página de descarga.");
        add("transcribed so far", "transcrites jusqu'ici", "transcritos hasta ahora");
        add("Maybe later", "Plus tard", "Quizás más tarde");
        add("Hi, I'm Thierry 👋 I built YaVoz to help people talk instead of type. If it makes your day easier and you feel like supporting it, any amount helps 🙏",
                "Salut, moi c'est Thierry 👋 J'ai créé YaVoz pour aider les gens à parler au lieu de taper. Si ça vous simplifie la vie et que vous avez envie de soutenir le projet, chaque montant compte 🙏",
                "Hola, soy Thierry 👋 Hice YaVoz para ayudar a la gente a hablar en vez de escribir. Si te hace la vida más fácil y quieres apoyarlo, cualquier monto ayuda 🙏");
        add("You can now support YaVoz — see the 💜 card in settings.",
                "Vous pouvez maintenant soutenir YaVoz — voir la carte 💜 dans les réglages.",
                "Ahora puedes apoyar YaVoz — mira la tarjeta 💜 en los ajustes.");
        add("The bubble now hides as soon as the keyboard closes.",
                "La bulle se cache maintenant dès que le clavier se ferme.",
                "La burbuja ahora se oculta en cuanto se cierra el teclado.");
        add("+  Add a language",
                "+  Ajouter une langue",
                "+  Agregar un idioma");
        add("On your phone: ",
                "Sur votre téléphone : ",
                "En tu teléfono: ");
        add(". It's never in the main list — always under the downloaded / installed section, usually near the bottom.",
                ". Elle n'est jamais dans la liste principale — toujours dans la section des applis téléchargées / installées, souvent tout en bas.",
                ". Nunca está en la lista principal — siempre en la sección de apps descargadas / instaladas, casi siempre abajo del todo.");
        add("1. Tap “Get a free key” and sign in (Google works).\n2. Tap “Create API Key”, give it any name, and copy it.\n3. Come back and tap “Paste”.",
                "1. Touchez « Obtenir une clé gratuite » et connectez-vous (Google fonctionne).\n2. Touchez « Create API Key », donnez-lui un nom et copiez-la.\n3. Revenez ici et touchez « Coller ».",
                "1. Toca «Obtener una clave gratis» e inicia sesión (sirve Google).\n2. Toca «Create API Key», ponle cualquier nombre y cópiala.\n3. Vuelve aquí y toca «Pegar».");
        add("AI cleanup",
                "Nettoyage IA",
                "Limpieza con IA");
        add("Accessibility → Downloaded apps (sometimes “Installed services”) → YaVoz",
                "Accessibilité → Applis téléchargées (parfois « Services installés ») → YaVoz",
                "Accesibilidad → Apps descargadas (a veces «Servicios instalados») → YaVoz");
        add("Accessibility → Installed apps (or “Installed services”) → YaVoz",
                "Accessibilité → Applications installées (ou « Services installés ») → YaVoz",
                "Accesibilidad → Aplicaciones instaladas (o «Servicios instalados») → YaVoz");
        add("Accessibility → scroll to “Downloaded apps” or “Installed services” → YaVoz",
                "Accessibilité → descendez jusqu'à « Applis téléchargées » ou « Services installés » → YaVoz",
                "Accesibilidad → baja hasta «Apps descargadas» o «Servicios instalados» → YaVoz");
        add("Settings → Accessibility features → Accessibility → YaVoz",
                "Paramètres → Fonctionnalités d'accessibilité → Accessibilité → YaVoz",
                "Ajustes → Funciones de accesibilidad → Accesibilidad → YaVoz");
        add("Settings → Additional settings (or System settings) → Accessibility → Downloaded apps → YaVoz",
                "Paramètres → Paramètres supplémentaires (ou Système) → Accessibilité → Applis téléchargées → YaVoz",
                "Ajustes → Ajustes adicionales (o Sistema) → Accesibilidad → Apps descargadas → YaVoz");
        add("Settings → Additional settings → Accessibility → Downloaded apps → YaVoz",
                "Paramètres → Paramètres supplémentaires → Accessibilité → Applis téléchargées → YaVoz",
                "Ajustes → Ajustes adicionales → Accesibilidad → Apps descargadas → YaVoz");
        add("Adds a 文A button that translates what you typed into another language. Most people don't need it — you can turn it on later.",
                "Ajoute un bouton 文A qui traduit ce que vous avez écrit dans une autre langue. La plupart des gens n'en ont pas besoin — vous pourrez l'activer plus tard.",
                "Agrega un botón 文A que traduce lo que escribiste a otro idioma. La mayoría no lo necesita — puedes activarlo más tarde.");
        add("Advanced settings",
                "Réglages avancés",
                "Ajustes avanzados");
        add("Agree & open settings",
                "Accepter et ouvrir les réglages",
                "Aceptar y abrir ajustes");
        add("Allow",
                "Autoriser",
                "Permitir");
        add("Allowed",
                "Autorisé",
                "Permitido");
        add("Almost: a step was skipped. Open settings to finish it — the bubble needs every step to work.",
                "Presque : une étape a été sautée. Ouvrez les réglages pour la terminer — la bulle a besoin de toutes les étapes pour fonctionner.",
                "Casi: te saltaste un paso. Abre los ajustes para terminarlo — la burbuja necesita todos los pasos para funcionar.");
        add("Android does that for apps installed outside the Play Store. Tap App info below → ⋮ (top right) → “Allow restricted settings” (you may need to confirm with your fingerprint or PIN), then come back and try again.",
                "Android fait ça pour les applis installées hors du Play Store. Touchez « Infos sur l'appli » ci-dessous → ⋮ (en haut à droite) → « Autoriser les paramètres restreints » (confirmez avec votre empreinte ou code si demandé), puis revenez et réessayez.",
                "Android hace eso con las apps instaladas fuera de Play Store. Toca «Info de la app» abajo → ⋮ (arriba a la derecha) → «Permitir ajustes restringidos» (puede pedir tu huella o PIN), luego vuelve e inténtalo otra vez.");
        add("App info",
                "Infos sur l'appli",
                "Info de la app");
        add("Back",
                "Retour",
                "Atrás");
        add("Bigger buttons, easier to hit",
                "Boutons plus grands, plus faciles à toucher",
                "Botones más grandes, más fáciles de tocar");
        add("Bubble",
                "Bulle",
                "Burbuja");
        add("Bubble moved back to the right edge",
                "Bulle replacée sur le bord droit",
                "Burbuja devuelta al borde derecho");
        add("Can't find YaVoz in the list?",
                "Vous ne trouvez pas YaVoz dans la liste ?",
                "¿No encuentras YaVoz en la lista?");
        add("Cancel",
                "Annuler",
                "Cancelar");
        add("Change",
                "Modifier",
                "Cambiar");
        add("Clear",
                "Effacer",
                "Borrar");
        add("Code words",
                "Mots-codes",
                "Palabras clave");
        add("Copied",
                "Copié",
                "Copiado");
        add("Copy",
                "Copier",
                "Copiar");
        add("Copy the key first",
                "Copiez d'abord la clé",
                "Primero copia la clave");
        add("Diagnostics",
                "Diagnostic",
                "Diagnóstico");
        add("Do you want to translate messages?",
                "Voulez-vous traduire des messages ?",
                "¿Quieres traducir mensajes?");
        add("Every other language stays one tap away under “More languages”.",
                "Toutes les autres langues restent à un toucher, sous « Plus de langues ».",
                "Los demás idiomas siguen a un toque en «Más idiomas».");
        add("Finish setup",
                "Terminer la configuration",
                "Terminar la configuración");
        add("Free — powers voice, translation and ✨ edits",
                "Gratuite — pour la voix, la traduction et les retouches ✨",
                "Gratis — para la voz, la traducción y las ediciones ✨");
        add("YaVoz follows you between them",
                "YaVoz vous suit de l'une à l'autre",
                "YaVoz te sigue entre ellos");
        add("YaVoz uses Accessibility only to:",
                "YaVoz utilise l'accessibilité uniquement pour :",
                "YaVoz usa la accesibilidad solo para:");
        add("YaVoz uses Groq to turn your voice into text. It's free — you just need a key.",
                "YaVoz utilise Groq pour transformer votre voix en texte. C'est gratuit — il vous faut juste une clé.",
                "YaVoz usa Groq para convertir tu voz en texto. Es gratis — solo necesitas una clave.");
        add("YaVoz works next to your keyboard using Android's Accessibility feature. Please read what that means:",
                "YaVoz fonctionne à côté de votre clavier grâce à la fonction Accessibilité d'Android. Voici ce que cela implique :",
                "YaVoz funciona junto a tu teclado gracias a la función de Accesibilidad de Android. Esto es lo que significa:");
        add("Get a free key",
                "Obtenir une clé gratuite",
                "Obtener una clave gratis");
        add("Get started",
                "Commencer",
                "Empezar");
        add("Got it",
                "Compris",
                "Entendido");
        add("Groq API key",
                "Clé API Groq",
                "Clave API de Groq");
        add("Groq key added",
                "Clé Groq ajoutée",
                "Clave de Groq agregada");
        add("If the bubble misbehaves: reproduce it, then copy this and send it over",
                "Si la bulle fait des siennes : reproduisez le problème, puis copiez ceci et envoyez-le",
                "Si la burbuja falla: repite el problema, copia esto y envíalo");
        add("Improve your text by voice",
                "Améliorez votre texte à la voix",
                "Mejora tu texto con la voz");
        add("It never:",
                "Elle ne fait jamais :",
                "Nunca:");
        add("Keep it running",
                "Laisser tourner",
                "Mantenerla activa");
        add("Key added",
                "Clé ajoutée",
                "Clave agregada");
        add("Languages I speak",
                "Langues que je parle",
                "Idiomas que hablo");
        add("Bubble size", "Taille de la bulle", "Tamaño de la burbuja");
        add("Small", "Petite", "Pequeña");
        add("Medium", "Moyenne", "Mediana");
        add("Large", "Grande", "Grande");
        add("Large bubble",
                "Grande bulle",
                "Burbuja grande");
        add("Microphone",
                "Microphone",
                "Micrófono");
        add("Microphone & notifications",
                "Micro et notifications",
                "Micrófono y notificaciones");
        add("More bubble options",
                "Plus d'options de bulle",
                "Más opciones de la burbuja");
        add("My List",
                "Ma liste",
                "Mi lista");
        add("Names and places, spelled your way",
                "Noms et lieux, écrits à votre façon",
                "Nombres y lugares, escritos a tu manera");
        add("Never writes in another language — stops it “hearing” Mandarin when you mumble. Turn off to dictate in any language.",
                "N'écrit jamais dans une autre langue — évite qu'elle « entende » du mandarin quand vous marmonnez. Désactivez pour dicter dans n'importe quelle langue.",
                "Nunca escribe en otro idioma — evita que «oiga» mandarín cuando murmuras. Desactívalo para dictar en cualquier idioma.");
        add("Next",
                "Suivant",
                "Siguiente");
        add("No, just dictation",
                "Non, juste la dictée",
                "No, solo dictado");
        add("Not now",
                "Plus tard",
                "Ahora no");
        add("Nothing yet.",
                "Rien pour l'instant.",
                "Nada por ahora.");
        add("One per line. If it still gets one wrong, add a fix like “in Vigado -> Envigado” — or select the wrong word in any text box and choose “Add to YaVoz words” from the menu.",
                "Un par ligne. Si un mot reste mal écrit, ajoutez une correction comme « in Vigado -> Envigado » — ou sélectionnez le mot dans n'importe quel champ et choisissez « Add to YaVoz words » dans le menu.",
                "Uno por línea. Si alguno sigue saliendo mal, agrega una corrección como «in Vigado -> Envigado» — o selecciona la palabra en cualquier campo y elige «Add to YaVoz words» en el menú.");
        add("Only while typing",
                "Seulement pendant la saisie",
                "Solo al escribir");
        add("Open",
                "Ouvrir",
                "Abrir");
        add("Open settings",
                "Ouvrir les réglages",
                "Abrir ajustes");
        add("Paste",
                "Coller",
                "Pegar");
        add("Pick a look for the bubble",
                "Choisissez un style pour la bulle",
                "Elige un estilo para la burbuja");
        add("Quick languages (up to 4)",
                "Langues rapides (jusqu'à 4)",
                "Idiomas rápidos (hasta 4)");
        add("Refresh",
                "Actualiser",
                "Actualizar");
        add("Removes ums, applies self-corrections (“3pm, no actually 4pm” → 4pm), fixes punctuation",
                "Enlève les « euh », applique vos corrections (« 15 h, non 16 h » → 16 h), corrige la ponctuation",
                "Quita las muletillas, aplica tus correcciones («a las 3, no, a las 4» → a las 4), corrige la puntuación");
        add("Reset bubble position",
                "Réinitialiser la position",
                "Restablecer posición");
        add("Run in the background",
                "Fonctionner en arrière-plan",
                "Funcionar en segundo plano");
        add("Run setup again",
                "Refaire la configuration",
                "Repetir la configuración");
        add("Say a phrase, get your text",
                "Dites une phrase, obtenez votre texte",
                "Di una frase, obtén tu texto");
        add("Say something…",
                "Dites quelque chose…",
                "Di algo…");
        add("Setup takes about a minute: two permissions, one switch, and a free key. You can change everything later.",
                "La configuration prend environ une minute : deux autorisations, un interrupteur et une clé gratuite. Vous pourrez tout changer plus tard.",
                "La configuración toma un minuto: dos permisos, un interruptor y una clave gratis. Puedes cambiarlo todo después.");
        add("Show the bubble only when the keyboard is open",
                "Afficher la bulle seulement quand le clavier est ouvert",
                "Mostrar la burbuja solo con el teclado abierto");
        add("Show the translate button",
                "Afficher le bouton de traduction",
                "Mostrar el botón de traducir");
        add("Skip",
                "Passer",
                "Omitir");
        add("Skip for now",
                "Passer pour l'instant",
                "Omitir por ahora");
        add("So YaVoz can hear you when you tap the mic. It only listens while the bubble shows it's recording.",
                "Pour que YaVoz vous entende quand vous touchez le micro. Elle n'écoute que pendant que la bulle indique l'enregistrement.",
                "Para que YaVoz te escuche cuando tocas el micrófono. Solo escucha mientras la burbuja muestra que está grabando.");
        add("Something still needs your OK",
                "Il manque encore votre accord pour quelque chose",
                "Aún falta tu permiso para algo");
        add("Stick to these languages when I speak",
                "M'en tenir à ces langues quand je parle",
                "Usar solo estos idiomas cuando hablo");
        add("Stops your phone from putting the bubble to sleep. YaVoz uses almost no battery when you're not dictating.",
                "Empêche votre téléphone de mettre la bulle en veille. YaVoz ne consomme presque rien quand vous ne dictez pas.",
                "Evita que tu teléfono duerma la burbuja. YaVoz casi no gasta batería cuando no dictas.");
        add("Switch greyed out, or a “Restricted setting” message?",
                "Interrupteur grisé, ou message « Paramètre restreint » ?",
                "¿Interruptor en gris o mensaje de «Ajuste restringido»?");
        add("Talk instead of type — in any app",
                "Parlez au lieu de taper — dans n'importe quelle appli",
                "Habla en vez de escribir — en cualquier app");
        add("Talk instead of type, in any app — with your normal keyboard.",
                "Parlez au lieu de taper, dans n'importe quelle appli — avec votre clavier habituel.",
                "Habla en vez de escribir, en cualquier app — con tu teclado de siempre.");
        add("Tap a button to use it · drag to move it",
                "Touchez un bouton pour l'utiliser · faites glisser pour déplacer",
                "Toca un botón para usarlo · arrastra para moverla");
        add("Tap below, find YaVoz, turn it on and confirm. Then come back here.",
                "Touchez ci-dessous, trouvez YaVoz, activez-la et confirmez. Puis revenez ici.",
                "Toca abajo, busca YaVoz, actívala y confirma. Luego vuelve aquí.");
        add("Tap here, then tap the mic and talk…",
                "Touchez ici, puis le micro, et parlez…",
                "Toca aquí, luego el micrófono, y habla…");
        add("Tap the box below — the bubble appears next to your keyboard.",
                "Touchez la case ci-dessous — la bulle apparaît à côté de votre clavier.",
                "Toca el cuadro de abajo — la burbuja aparece junto a tu teclado.");
        add("Tap the box, then use the bubble",
                "Touchez la case, puis utilisez la bulle",
                "Toca el cuadro y usa la burbuja");
        add("Tap to talk · hold to push-to-talk",
                "Touchez pour parler · maintenez pour parler en continu",
                "Toca para hablar · mantén pulsado para hablar");
        add("Test",
                "Tester",
                "Probar");
        add("Testing…",
                "Test en cours…",
                "Probando…");
        add("That doesn't look like a Groq key (it starts with gsk_)",
                "Ça ne ressemble pas à une clé Groq (elle commence par gsk_)",
                "Eso no parece una clave de Groq (empieza por gsk_)");
        add("The 文A button translates what you typed",
                "Le bouton 文A traduit ce que vous avez écrit",
                "El botón 文A traduce lo que escribiste");
        add("Theme",
                "Thème",
                "Tema");
        add("Translate to…",
                "Traduire en…",
                "Traducir a…");
        add("Translate what you typed",
                "Traduisez ce que vous avez écrit",
                "Traduce lo que escribiste");
        add("Translation",
                "Traduction",
                "Traducción");
        add("Try it",
                "Essayez",
                "Pruébalo");
        add("Turn off if you only dictate — the bubble gets smaller",
                "Désactivez si vous ne faites que dicter — la bulle devient plus petite",
                "Desactívalo si solo dictas — la burbuja se hace más pequeña");
        add("Turn on YaVoz in Accessibility",
                "Activer YaVoz dans Accessibilité",
                "Activar YaVoz en Accesibilidad");
        add("Turn on the bubble",
                "Activer la bulle",
                "Activar la burbuja");
        add("Turned on",
                "Activée",
                "Activada");
        add("Alert me if the bubble gets switched off", "M'avertir si la bulle est désactivée", "Avisarme si la burbuja se desactiva");
        add("A quiet notification with a shortcut to turn it back on.", "Une notification discrète avec un raccourci pour la réactiver.", "Una notificación discreta con un acceso directo para reactivarla.");
        add("Bubble status", "État de la bulle", "Estado de la burbuja");
        add("Bubble is off", "La bulle est désactivée", "La burbuja está desactivada");
        add("Android switched it off. Tap to turn it back on.", "Android l'a désactivée. Touchez pour la réactiver.", "Android la desactivó. Toca para reactivarla.");
        add("Vibrate on tap",
                "Vibrer au toucher",
                "Vibrar al tocar");
        add("What you dictate (and the text you ask to rewrite or translate) is sent to Groq to process, and isn't stored by YaVoz.",
                "Ce que vous dictez (et le texte que vous demandez de reformuler ou traduire) est envoyé à Groq pour être traité, et n'est pas conservé par YaVoz.",
                "Lo que dictas (y el texto que pides reescribir o traducir) se envía a Groq para procesarlo, y YaVoz no lo guarda.");
        add("What's new",
                "Nouveautés",
                "Novedades");
        add("Which languages do you speak? YaVoz follows you between them.",
                "Quelles langues parlez-vous ? YaVoz vous suit de l'une à l'autre.",
                "¿Qué idiomas hablas? YaVoz te sigue entre ellos.");
        add("Works on its own or mid-sentence (“send it to my email”). One per line: phrase => text. Several ways to say it: separate with |. Use \\n for a new line, and {date} {time} {day} {tomorrow} {year} for today's values.",
                "Fonctionne seul ou au milieu d'une phrase (« envoie-le à mon email »). Un par ligne : phrase => texte. Plusieurs façons de le dire : séparez par |. Utilisez \\n pour un retour à la ligne, et {date} {time} {day} {tomorrow} {year} pour les valeurs du jour.",
                "Funciona sola o en medio de una frase («envíalo a mi email»). Una por línea: frase => texto. Varias formas de decirla: sepáralas con |. Usa \\n para un salto de línea y {date} {time} {day} {tomorrow} {year} para los valores de hoy.");
        add("Words YaVoz should spell your way. One per line.\nExample: Envigado\nIf it keeps mishearing one, write what it hears -> what you want.\nExample: in Vigado -> Envigado\nTip: select a wrong word in any text box and tap “Add to YaVoz words”.",
                "Les mots que YaVoz doit écrire à votre façon. Un par ligne.\nExemple : Envigado\nS'il entend toujours mal un mot, écrivez ce qu'il entend -> ce que vous voulez.\nExemple : in Vigado -> Envigado\nAstuce : sélectionnez un mot mal écrit dans n'importe quel champ et touchez « Add to YaVoz words ».",
                "Palabras que YaVoz debe escribir a tu manera. Una por línea.\nEjemplo: Envigado\nSi sigue oyendo mal una, escribe lo que oye -> lo que quieres.\nEjemplo: in Vigado -> Envigado\nConsejo: selecciona una palabra mal escrita en cualquier campo y toca «Add to YaVoz words».");
        add("Say a short phrase and YaVoz types the full text. One per line: phrase => text.\nExample: my email => you@example.com\nSeveral ways to say it? Separate them with |.\nExample: my email | email address => you@example.com\n\\n starts a new line. {date} {time} {day} {tomorrow} {year} fill in today's values.\nExample: today => {date}",
                "Dites une courte phrase et YaVoz tape le texte complet. Un par ligne : phrase => texte.\nExemple : mon email => vous@exemple.com\nPlusieurs façons de le dire ? Séparez-les par |.\nExemple : mon email | adresse email => vous@exemple.com\n\\n crée un retour à la ligne. {date} {time} {day} {tomorrow} {year} insèrent les valeurs du jour.\nExemple : aujourd'hui => {date}",
                "Di una frase corta y YaVoz escribe el texto completo. Una por línea: frase => texto.\nEjemplo: mi email => tu@ejemplo.com\n¿Varias formas de decirla? Sepáralas con |.\nEjemplo: mi email | correo => tu@ejemplo.com\n\\n crea un salto de línea. {date} {time} {day} {tomorrow} {year} ponen los valores de hoy.\nEjemplo: hoy => {date}");
        add("Yes, add it",
                "Oui, ajoutez-le",
                "Sí, agrégalo");
        add("You'll also be asked about notifications: Android requires a small notification while recording.",
                "On vous demandera aussi les notifications : Android exige une petite notification pendant l'enregistrement.",
                "También se te pedirán las notificaciones: Android exige una pequeña notificación mientras grabas.");
        add("You're set",
                "C'est prêt",
                "Todo listo");
        add("Your free voice key",
                "Votre clé vocale gratuite",
                "Tu clave de voz gratis");
        add("Your languages",
                "Vos langues",
                "Tus idiomas");
        add("•  notice when you tap into a text box, so the bubble can appear\n•  type the words you dictate into that box\n•  read the text in that box only when you tap ✨ or 文A, to rewrite or translate it",
                "•  repérer quand vous touchez un champ de texte, pour faire apparaître la bulle\n•  écrire dans ce champ les mots que vous dictez\n•  lire le texte de ce champ uniquement quand vous touchez ✨ ou 文A, pour le reformuler ou le traduire",
                "•  detectar cuándo tocas un campo de texto, para que aparezca la burbuja\n•  escribir en ese campo las palabras que dictas\n•  leer el texto de ese campo solo cuando tocas ✨ o 文A, para reescribirlo o traducirlo");
        add("•  reads password fields\n•  collects anything while you're not using the bubble\n•  taps or acts in apps on its own",
                "•  lire les champs de mot de passe\n•  collecter quoi que ce soit quand vous n'utilisez pas la bulle\n•  toucher ou agir dans les applis de lui-même",
                "•  leer campos de contraseña\n•  recopilar nada mientras no usas la burbuja\n•  tocar ni actuar en las apps por su cuenta");
        add("Add your Groq API key in the YaVoz app",
                "Ajoutez votre clé API Groq dans l'appli YaVoz",
                "Agrega tu clave API de Groq en la app YaVoz");
        add("Groq key rejected — check it in the YaVoz app",
                "Clé Groq refusée — vérifiez-la dans l'appli YaVoz",
                "Clave de Groq rechazada — revísala en la app YaVoz");
        add("Groq rate limit — try again in a moment",
                "Limite Groq atteinte — réessayez dans un instant",
                "Límite de Groq alcanzado — inténtalo en un momento");
        add("The AI returned nothing",
                "L'IA n'a rien renvoyé",
                "La IA no devolvió nada");
        add("Allow the microphone in the YaVoz app",
                "Autorisez le micro dans l'appli YaVoz",
                "Permite el micrófono en la app YaVoz");
        add("Field changed — text is on your clipboard",
                "Champ changé — le texte est dans le presse-papiers",
                "Cambiaste de campo — el texto está en el portapapeles");
        add("Field changed — translation is on your clipboard",
                "Champ changé — la traduction est dans le presse-papiers",
                "Cambiaste de campo — la traducción está en el portapapeles");
        add("No speech detected",
                "Aucune parole détectée",
                "No se detectó voz");
        add("Nothing to translate yet",
                "Rien à traduire pour l'instant",
                "Nada que traducir todavía");
        add("Tap a text field first",
                "Touchez d'abord un champ de texte",
                "Primero toca un campo de texto");
        add("This app didn't accept the text — it's on your clipboard",
                "Cette appli a refusé le texte — il est dans le presse-papiers",
                "Esta app no aceptó el texto — está en el portapapeles");
        add("This app didn't accept the translation",
                "Cette appli a refusé la traduction",
                "Esta app no aceptó la traducción");
        add("Android blocked the microphone — open YaVoz once and try again",
                "Android a bloqué le micro — ouvrez YaVoz une fois et réessayez",
                "Android bloqueó el micrófono — abre YaVoz una vez e inténtalo de nuevo");
        add("Android blocked the microphone",
                "Android a bloqué le micro",
                "Android bloqueó el micrófono");
        add("Simpler settings: power-user options are now under “Advanced settings”.",
                "Réglages simplifiés : les options avancées sont maintenant dans « Réglages avancés ».",
                "Ajustes más simples: las opciones avanzadas ahora están en «Ajustes avanzados».");
        add("YaVoz now speaks your phone's language (English, French or Spanish).",
                "YaVoz parle maintenant la langue de votre téléphone (anglais, français ou espagnol).",
                "YaVoz ahora habla el idioma de tu teléfono (inglés, francés o español).");
        add("Don't need translation? Turn off the translate button and the bubble gets smaller.",
                "Pas besoin de traduction ? Désactivez le bouton de traduction et la bulle devient plus petite.",
                "¿No necesitas traducir? Desactiva el botón de traducir y la burbuja se hace más pequeña.");
    }

    /** Translated text, or the English original when there's no translation (names, examples, numbers). */
    public static String t(String en) {
        if (en == null) return null;
        String lang = Locale.getDefault().getLanguage();
        Map<String, String> m = "fr".equals(lang) ? FR : "es".equals(lang) ? ES : null;
        if (m == null) return en;
        String v = m.get(en);
        return v != null ? v : en;
    }
}
