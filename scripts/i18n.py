# Generates launcher/res/values*/strings.xml, the launcher's UI text in every language.
# Usage: python3 scripts/i18n.py launcher/res
# Each entry lists: en (default, used for any other language), es, fr, pt, de, it, uk.
import os, sys
L = ["", "es", "fr", "pt", "de", "it", "uk"]
S = {
"app_name": ["Ariza TV"]*7,
"a11y_desc": ["Keeps this launcher as the home screen and opens Live TV on power-on.",
  "Mantiene este launcher como pantalla de inicio y abre la TV al encender.",
  "Garde ce launcher comme écran d'accueil et ouvre la TV à l'allumage.",
  "Mantém este launcher como tela inicial e abre a TV ao ligar.",
  "Behält diesen Launcher als Startbildschirm und öffnet beim Einschalten Live-TV.",
  "Mantiene questo launcher come schermata iniziale e apre la TV all'accensione.",
  "Залишає цей лаунчер головним екраном і відкриває ТБ при увімкненні."],
"section_apps": ["Apps","Apps","Applications","Apps","Apps","App","Застосунки"],
"section_inputs": ["Inputs","Entradas","Entrées","Entradas","Eingänge","Ingressi","Джерела"],
"section_all_apps": ["All apps","Todas las apps","Toutes les applications","Todos os apps","Alle Apps","Tutte le app","Усі застосунки"],
"section_start": ["Startup","Inicio","Démarrage","Início","Start","Avvio","Запуск"],
"section_monitor": ["Monitoring","Monitorización","Surveillance","Monitorização","Überwachung","Monitoraggio","Моніторинг"],
"settings": ["Settings","Ajustes","Paramètres","Configurações","Einstellungen","Impostazioni","Налаштування"],
"yes": ["Yes","Sí","Oui","Sim","Ja","Sì","Так"],
"no": ["No","No","Non","Não","Nein","No","Ні"],
"tv_on_power": ["TV on power-on","TV al encender","TV à l'allumage","TV ao ligar","TV beim Einschalten","TV all'accensione","ТБ при увімкненні"],
"toast_tv_on": ["Live TV will open on power-on","La TV se abrirá al encender","La TV s'ouvrira à l'allumage","A TV abrirá ao ligar","Live-TV öffnet sich beim Einschalten","La TV si aprirà all'accensione","ТБ відкриватиметься при увімкненні"],
"toast_tv_off": ["Power-on will stay on this screen","Al encender se quedará en esta pantalla","À l'allumage, cet écran restera affiché","Ao ligar, ficará nesta tela","Beim Einschalten bleibt dieser Bildschirm","All'accensione resterà questa schermata","При увімкненні залишиться цей екран"],
"usb_debugging": ["USB debugging","Depuración USB","Débogage USB","Depuração USB","USB-Debugging","Debug USB","Налагодження USB"],
"toast_adb_off": ["Debugging off: nobody can connect to the TV","Depuración desactivada: nadie puede conectarse a la TV","Débogage désactivé : personne ne peut se connecter à la TV","Depuração desativada: ninguém pode se conectar à TV","Debugging aus: niemand kann sich mit dem Fernseher verbinden","Debug disattivato: nessuno può collegarsi alla TV","Налагодження вимкнено: ніхто не може під'єднатися до ТБ"],
"toast_adb_on": ["Debugging on: a computer on your network can manage the TV","Depuración activada: un ordenador de tu red puede gestionar la TV","Débogage activé : un ordinateur de votre réseau peut gérer la TV","Depuração ativada: um computador da sua rede pode gerenciar a TV","Debugging an: ein Computer in deinem Netzwerk kann den Fernseher verwalten","Debug attivato: un computer della tua rete può gestire la TV","Налагодження увімкнено: комп'ютер у вашій мережі може керувати ТБ"],
"toast_no_permission": ["No permission: change it in Developer options","Sin permiso: cámbialo en Opciones de desarrollador","Pas d'autorisation : modifiez-le dans les Options pour les développeurs","Sem permissão: altere nas Opções do desenvolvedor","Keine Berechtigung: ändere es in den Entwickleroptionen","Nessuna autorizzazione: modificalo in Opzioni sviluppatore","Немає дозволу: змініть це в параметрах розробника"],
"google_launcher": ["Google launcher","Launcher de Google","Launcher Google","Launcher do Google","Google-Launcher","Launcher Google","Лаунчер Google"],
"toast_google_unavailable": ["Google launcher not available","Launcher de Google no disponible","Launcher Google indisponible","Launcher do Google indisponível","Google-Launcher nicht verfügbar","Launcher Google non disponibile","Лаунчер Google недоступний"],
"default_prefix": ["Default","Por defecto","Par défaut","Padrão","Standard","Predefinito","За замовчуванням"],
"default_title": ["Default launcher","Launcher por defecto","Launcher par défaut","Launcher padrão","Standard-Launcher","Launcher predefinito","Лаунчер за замовчуванням"],
"toast_home_ours": ["The Home button will open %1$s","El botón Home abrirá %1$s","Le bouton Accueil ouvrira %1$s","O botão Início abrirá %1$s","Die Home-Taste öffnet %1$s","Il tasto Home aprirà %1$s","Кнопка «Додому» відкриватиме %1$s"],
"toast_home_google": ["The Home button will open Google TV. To come back, open \"%1$s\" from its apps","El botón Home abrirá Google TV. Para volver: abre \"%1$s\" desde sus apps","Le bouton Accueil ouvrira Google TV. Pour revenir, ouvrez « %1$s » depuis ses applications","O botão Início abrirá o Google TV. Para voltar, abra \"%1$s\" nos apps","Die Home-Taste öffnet Google TV. Zum Zurückkehren öffne „%1$s“ in den Apps","Il tasto Home aprirà Google TV. Per tornare, apri \"%1$s\" dalle app","Кнопка «Додому» відкриватиме Google TV. Щоб повернутися, відкрийте «%1$s» серед застосунків"],
"free_ram": ["Free up RAM","Liberar RAM","Libérer la RAM","Liberar RAM","RAM freigeben","Libera RAM","Звільнити RAM"],
"speed_test": ["Speed test","Test de velocidad","Test de débit","Teste de velocidade","Speedtest","Test velocità","Тест швидкості"],
"manage_apps": ["Manage apps","Gestionar apps","Gérer les applis","Gerenciar apps","Apps verwalten","Gestisci app","Застосунки"],
"network": ["Network","Red","Réseau","Rede","Netzwerk","Rete","Мережа"],
"storage": ["Storage","Almacenamiento","Stockage","Armazenamento","Speicher","Archiviazione","Сховище"],
"ram_card": ["RAM","Memoria RAM","Mémoire RAM","Memória RAM","Arbeitsspeicher","Memoria RAM","Пам'ять RAM"],
"internet_speed": ["Internet speed","Velocidad internet","Débit internet","Velocidade da internet","Internet-Tempo","Velocità internet","Швидкість інтернету"],
"uptime": ["On for","Encendida desde","Allumée depuis","Ligada há","Eingeschaltet seit","Accesa da","Увімкнено"],
"since_reboot": ["Since last restart","Desde el último reinicio","Depuis le dernier redémarrage","Desde o último reinício","Seit dem letzten Neustart","Dall'ultimo riavvio","Від останнього перезапуску"],
"uptime_hm": ["%1$d h %2$d min"]*6+["%1$d год %2$d хв"],
"uptime_m": ["%1$d min"]*6+["%1$d хв"],
"press_speed_test": ["Press \"%1$s\"","Pulsa \"%1$s\"","Appuyez sur « %1$s »","Pressione \"%1$s\"","Drücke „%1$s“","Premi \"%1$s\"","Натисніть «%1$s»"],
"free_fmt": ["Free: %1$s","Libre: %1$s","Libre : %1$s","Livre: %1$s","Frei: %1$s","Libera: %1$s","Вільно: %1$s"],
"no_connection": ["No connection","Sin conexión","Pas de connexion","Sem conexão","Keine Verbindung","Nessuna connessione","Немає з'єднання"],
"connected": ["Connected","Conectada","Connectée","Conectada","Verbunden","Connessa","Підключено"],
"ram_freed": ["Freed: %1$s · Free: %2$s","Memoria liberada: %1$s · Libre: %2$s","Mémoire libérée : %1$s · Libre : %2$s","Memória liberada: %1$s · Livre: %2$s","Freigegeben: %1$s · Frei: %2$s","Memoria liberata: %1$s · Libera: %2$s","Звільнено: %1$s · Вільно: %2$s"],
"measuring": ["Measuring…","Midiendo…","Mesure…","Medindo…","Messe…","Misurazione…","Вимірювання…"],
"downloading": ["Downloading 25 MB","Descargando 25 MB","Téléchargement de 25 MB","Baixando 25 MB","Lade 25 MB herunter","Download di 25 MB","Завантаження 25 MB"],
"response": ["Response: %1$d ms","Respuesta: %1$d ms","Réponse : %1$d ms","Resposta: %1$d ms","Antwortzeit: %1$d ms","Risposta: %1$d ms","Відгук: %1$d мс"],
"error": ["Error","Error","Erreur","Erro","Fehler","Errore","Помилка"],
"no_internet": ["No internet connection","Sin conexión a internet","Pas de connexion internet","Sem conexão com a internet","Keine Internetverbindung","Nessuna connessione a internet","Немає підключення до інтернету"],
"hidden_toast": ["%1$s hidden. Show it again from \"Hidden\" at the end of All apps","%1$s oculta. Vuelve a mostrarla desde \"Ocultas\", al final de Todas las apps","%1$s masquée. Réaffichez-la depuis « Masquées », à la fin de Toutes les applications","%1$s oculto. Mostre de novo em \"Ocultos\", no fim de Todos os apps","%1$s ausgeblendet. Wieder anzeigen über „Ausgeblendet“ am Ende von Alle Apps","%1$s nascosta. Mostrala di nuovo da \"Nascoste\", in fondo a Tutte le app","%1$s приховано. Повернути можна в «Приховані» наприкінці «Усі застосунки»"],
"hidden_drawer": ["Hidden (%1$d)","Ocultas (%1$d)","Masquées (%1$d)","Ocultos (%1$d)","Ausgeblendet (%1$d)","Nascoste (%1$d)","Приховані (%1$d)"],
"hidden_title": ["Hidden apps","Apps ocultas","Applis masquées","Apps ocultos","Ausgeblendete Apps","App nascoste","Приховані застосунки"],
"hidden_hint": ["Choose an app to show it again","Elige una app para volver a mostrarla","Choisissez une appli pour la réafficher","Escolha um app para mostrá-lo de novo","Wähle eine App, um sie wieder anzuzeigen","Scegli un'app per mostrarla di nuovo","Виберіть застосунок, щоб знову показати його"],
"hidden_none": ["No hidden apps","No hay apps ocultas","Aucune appli masquée","Nenhum app oculto","Keine ausgeblendeten Apps","Nessuna app nascosta","Немає прихованих застосунків"],
"unhidden_toast": ["%1$s is visible again","%1$s vuelve a estar visible","%1$s est de nouveau visible","%1$s está visível de novo","%1$s ist wieder sichtbar","%1$s è di nuovo visibile","%1$s знову видно"],
"fav_add": ["Add to favourites","Añadir a favoritas","Ajouter aux favoris","Adicionar aos favoritos","Zu Favoriten hinzufügen","Aggiungi ai preferiti","Додати в улюблені"],
"fav_remove": ["Remove from favourites","Quitar de favoritas","Retirer des favoris","Remover dos favoritos","Aus Favoriten entfernen","Rimuovi dai preferiti","Прибрати з улюблених"],
"fav_added": ["%1$s added to favourites","%1$s añadida a favoritas","%1$s ajoutée aux favoris","%1$s adicionado aos favoritos","%1$s zu Favoriten hinzugefügt","%1$s aggiunta ai preferiti","%1$s додано в улюблені"],
"fav_removed": ["%1$s removed from favourites","%1$s quitada de favoritas","%1$s retirée des favoris","%1$s removido dos favoritos","%1$s aus Favoriten entfernt","%1$s rimossa dai preferiti","%1$s прибрано з улюблених"],
"move_hint": ["Move with ◀ ▶ · press OK to save","Mueve con ◀ ▶ · pulsa OK para guardar","Déplacez avec ◀ ▶ · OK pour enregistrer","Mova com ◀ ▶ · OK para salvar","Mit ◀ ▶ verschieben · OK zum Speichern","Sposta con ◀ ▶ · OK per salvare","Переміщуйте ◀ ▶ · OK, щоб зберегти"],
"save_failed": ["Couldn't save the order","No se pudo guardar el orden","Impossible d'enregistrer l'ordre","Não foi possível salvar a ordem","Reihenfolge konnte nicht gespeichert werden","Impossibile salvare l'ordine","Не вдалося зберегти порядок"],
"menu_size": ["Size: %1$s","Tamaño: %1$s","Taille : %1$s","Tamanho: %1$s","Größe: %1$s","Dimensione: %1$s","Розмір: %1$s"],
"menu_ram": ["RAM in use: %1$s","RAM en uso: %1$s","RAM utilisée : %1$s","RAM em uso: %1$s","RAM-Nutzung: %1$s","RAM in uso: %1$s","Використано RAM: %1$s"],
"menu_version": ["Version %1$s","Versión %1$s","Version %1$s","Versão %1$s","Version %1$s","Versione %1$s","Версія %1$s"],
"system_app": ["system app","app del sistema","appli système","app do sistema","System-App","app di sistema","системний застосунок"],
"move": ["Move","Mover de posición","Déplacer","Mover","Verschieben","Sposta","Перемістити"],
"app_info": ["App info","Información de la app","Infos sur l'appli","Informações do app","App-Info","Informazioni app","Про застосунок"],
"hide": ["Hide from screen","Ocultar de la pantalla","Masquer de l'écran","Ocultar da tela","Ausblenden","Nascondi dalla schermata","Приховати з екрана"],
"uninstall": ["Uninstall","Desinstalar","Désinstaller","Desinstalar","Deinstallieren","Disinstalla","Видалити"],
"size_detail": ["%1$s (app %2$s · data %3$s · cache %4$s)","%1$s (app %2$s · datos %3$s · caché %4$s)","%1$s (appli %2$s · données %3$s · cache %4$s)","%1$s (app %2$s · dados %3$s · cache %4$s)","%1$s (App %2$s · Daten %3$s · Cache %4$s)","%1$s (app %2$s · dati %3$s · cache %4$s)","%1$s (застосунок %2$s · дані %3$s · кеш %4$s)"],
"size_app_only": ["%1$s (app only)","%1$s (solo la app)","%1$s (appli seule)","%1$s (só o app)","%1$s (nur App)","%1$s (solo app)","%1$s (лише застосунок)"],
"unavailable": ["not available","no disponible","indisponible","indisponível","nicht verfügbar","non disponibile","недоступно"],
"not_running": ["not running","no se está ejecutando","pas en cours d'exécution","não está em execução","läuft nicht","non in esecuzione","не запущено"],
"running_unmeasured": ["running (not measured yet)","en ejecución (aún sin medir)","en cours (pas encore mesurée)","em execução (ainda sem medição)","läuft (noch nicht gemessen)","in esecuzione (non ancora misurata)","запущено (ще не виміряно)"],
"measured_now": ["measured now","medido ahora","mesurée à l'instant","medido agora","gerade gemessen","misurata ora","виміряно щойно"],
"measured_ago": ["measured %1$d min ago","medido hace %1$d min","mesurée il y a %1$d min","medido há %1$d min","vor %1$d Min. gemessen","misurata %1$d min fa","виміряно %1$d хв тому"],
"section_optimize": ["Optimization","Optimización","Optimisation","Otimização","Optimierung","Ottimizzazione","Оптимізація"],
"opt_status": ["Status","Estado","État","Estado","Status","Stato","Стан"],
"opt_all_done": ["Your TV is 100% optimised","Tu TV está 100% optimizada","Votre TV est optimisée à 100 %","Sua TV está 100% otimizada","Dein Fernseher ist zu 100 % optimiert","La tua TV è ottimizzata al 100%","Ваш ТБ оптимізовано на 100%"],
"opt_pending": ["%1$d left to do","Quedan %1$d por hacer","Encore %1$d à faire","Faltam %1$d","Noch %1$d offen","Ne restano %1$d","Залишилось: %1$d"],
"opt_anim": ["Fast animations","Animaciones rápidas","Animations rapides","Animações rápidas","Schnelle Animationen","Animazioni rapide","Швидкі анімації"],
"opt_bloat": ["Disable bloatware (%1$d)","Desactivar bloatware (%1$d)","Désactiver les applis inutiles (%1$d)","Desativar bloatware (%1$d)","Bloatware deaktivieren (%1$d)","Disattiva bloatware (%1$d)","Вимкнути зайві застосунки (%1$d)"],
"opt_bloat_done": ["Bloatware disabled","Bloatware desactivado","Applis inutiles désactivées","Bloatware desativado","Bloatware deaktiviert","Bloatware disattivato","Зайві застосунки вимкнено"],
"opt_saver": ["Burn-in-safe screensaver","Salvapantallas seguro","Économiseur anti-marquage","Protetor de tela seguro","Sicherer Bildschirmschoner","Salvaschermo sicuro","Безпечна заставка"],
"opt_home": ["Home button → %1$s","Botón Home → %1$s","Bouton Accueil → %1$s","Botão Início → %1$s","Home-Taste → %1$s","Tasto Home → %1$s","Кнопка «Додому» → %1$s"],
"opt_adb": ["USB debugging off","Depuración USB desactivada","Débogage USB désactivé","Depuração USB desativada","USB-Debugging aus","Debug USB disattivato","Налагодження USB вимкнено"],
"opt_space": ["Enough free storage","Espacio libre suficiente","Espace libre suffisant","Espaço livre suficiente","Genug freier Speicher","Spazio libero sufficiente","Достатньо вільного місця"],
"opt_already": ["Already optimised","Ya está optimizado","Déjà optimisé","Já otimizado","Bereits optimiert","Già ottimizzato","Вже оптимізовано"],
"opt_press_disable": ["Disable the app on the next screen","Inhabilita la app en la siguiente pantalla","Désactivez l'appli à l'écran suivant","Desative o app na próxima tela","Deaktiviere die App im nächsten Bildschirm","Disattiva l'app nella schermata successiva","Вимкніть застосунок на наступному екрані"],
}
W = [["Clear","Partly cloudy","Cloudy","Fog","Drizzle","Rain","Snow","Showers","Snow showers","Thunderstorm"],
 ["Despejado","Poco nuboso","Nublado","Niebla","Llovizna","Lluvia","Nieve","Chubascos","Nevadas","Tormenta"],
 ["Dégagé","Peu nuageux","Nuageux","Brouillard","Bruine","Pluie","Neige","Averses","Averses de neige","Orage"],
 ["Limpo","Pouco nublado","Nublado","Nevoeiro","Chuvisco","Chuva","Neve","Aguaceiros","Aguaceiros de neve","Trovoada"],
 ["Klar","Leicht bewölkt","Bewölkt","Nebel","Nieselregen","Regen","Schnee","Schauer","Schneeschauer","Gewitter"],
 ["Sereno","Poco nuvoloso","Nuvoloso","Nebbia","Pioviggine","Pioggia","Neve","Rovesci","Rovesci di neve","Temporale"],
 ["Ясно","Мінлива хмарність","Хмарно","Туман","Мряка","Дощ","Сніг","Зливи","Снігопад","Гроза"]]
def esc(t):
    t = t.replace("&","&amp;").replace("<","&lt;").replace("'","\\'").replace('"','\\"')
    return t
root = sys.argv[1]
for i, l in enumerate(L):
    d = os.path.join(root, "values" + ("-" + l if l else ""))
    os.makedirs(d, exist_ok=True)
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Generated by scripts/i18n.py: edit that file, not this one. -->', '<resources>']
    for k, v in S.items():
        if i and k == "app_name": continue
        fmt = ' formatted="false"' if "%" in v[i] and "$" not in v[i] else ""
        out.append(f'    <string name="{k}"{fmt}>{esc(v[i])}</string>')
    out.append('    <string-array name="weather">')
    out += [f'        <item>{esc(x)}</item>' for x in W[i]]
    out += ['    </string-array>', '</resources>', '']
    open(os.path.join(d, "strings.xml"), "w").write("\n".join(out))
print("ok", len(S), "strings x", len(L))
