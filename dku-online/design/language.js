// Same-origin, per-principal presentation preference. Only explicit choices are persisted.
(function(global){
  'use strict';
  const multilingual=['native','profile'].includes(global.document?.currentScript?.dataset.mode);
  const baseLanguages={zh:'简体中文',en:'English'};
  const extraLanguages={es:'Español',fr:'Français',ar:'العربية',ru:'Русский',kk:'Қазақша',de:'Deutsch',ko:'한국어',ja:'日本語',pt:'Português'};
  const pickerNames={...baseLanguages,...extraLanguages,'zh-Hant':'繁體中文'};
  // Display order is independent of the translation columns below.
  const pickerOrder=['zh','zh-Hant','en','ja','ko','es','fr','de','pt','ru','kk','ar'];
  const chinese=l=>l==='zh'||l==='zh-Hant';
  const names=multilingual?pickerNames:baseLanguages;
  const codes=Object.keys({...baseLanguages,...extraLanguages});
  const supported=x=>Object.hasOwn(names,x);
  const suggest=value=>{
    const [code,script]=String(value).toLowerCase().split(/[-_]/);
    if(multilingual&&code==='zh'&&['hant','tw','hk','mo'].includes(script))return 'zh-Hant';
    return supported(code)?code:'en';
  };
  // UI only. Keep the existing bilingual content and save format.
  // Columns: en | es | fr | ar | ru | kk | de | ko | ja | pt
  const labels=new Map();
  if(multilingual){
    // Additional rows may prepend Chinese for strings outside CampusWords.
    const rows=`Overview|Resumen|Aperçu|نظرة عامة|Обзор|Шолу|Übersicht|개요|概要|Visão geral
Today|Hoy|Aujourd’hui|اليوم|Сегодня|Бүгін|Heute|오늘|今日|Hoje
Campus map|Mapa del campus|Plan du campus|خريطة الحرم|Карта кампуса|Кампус картасы|Campusplan|캠퍼스 지도|キャンパスマップ|Mapa do campus
Community|Comunidad|Communauté|المجتمع|Сообщество|Қауымдастық|Community|커뮤니티|コミュニティ|Comunidade
Journal|Diario|Journal|اليوميات|Дневник|Күнделік|Tagebuch|일지|日誌|Diário
Resources|Recursos|Ressources|الموارد|Ресурсы|Ресурстар|Ressourcen|자료|資料|Recursos
General|General|Général|عام|Основные|Жалпы|Allgemein|일반|一般|Geral
Photo studio|Estudio de fotos|Studio photo|استوديو الصور|Фотостудия|Фотостудия|Fotostudio|사진관|フォトスタジオ|Estúdio de fotos
My campus|Mi campus|Mon campus|حرمي الجامعي|Мой кампус|Менің кампусым|Mein Campus|내 캠퍼스|マイキャンパス|Meu campus
Controls|Controles|Commandes|التحكم|Управление|Басқару|Steuerung|조작법|操作方法|Controles
Campus|Campus|Campus|الحرم الجامعي|Кампус|Кампус|Campus|캠퍼스|キャンパス|Campus
Personal|Personal|Personnel|شخصي|Личное|Жеке|Persönlich|개인|個人|Pessoal
Settings|Ajustes|Réglages|الإعدادات|Настройки|Баптаулар|Einstellungen|설정|設定|Configurações
Search tools or places|Buscar herramientas o lugares|Outils ou lieux|ابحث عن أدوات أو أماكن|Поиск инструментов и мест|Құрал не орын іздеу|Tools oder Orte suchen|도구 또는 장소 검색|ツールや場所を検索|Buscar ferramentas ou locais
Search campus: |Buscar en el campus: |Sur le campus : |البحث في الحرم: |На кампусе: |Кампус бойынша іздеу: |Campus durchsuchen: |캠퍼스 검색: |キャンパス内検索：|Buscar no campus:\u0020
Campus navigation|Navegación|Navigation|التنقل في الحرم|Навигация|Бағыттау|Navigation|길찾기|キャンパス案内|Navegação
Quests|Misiones|Missions|المهام|Задания|Тапсырмалар|Aufgaben|퀘스트|クエスト|Missões
Light and sound|Luz y sonido|Lumière et son|الإضاءة والصوت|Свет и звук|Жарық пен дыбыс|Licht und Ton|조명 및 소리|光と音|Luz e som
Continue as guest|Continuar como invitado|Continuer en tant qu’invité|المتابعة كضيف|Войти как гость|Қонақ ретінде кіру|Als Gast fortfahren|게스트로 계속|ゲストとして続ける|Continuar como visitante
Explore campus|Explorar el campus|Explorer le campus|استكشف الحرم|Изучить кампус|Кампусты аралау|Campus erkunden|캠퍼스 둘러보기|キャンパスを探索|Explorar o campus
Buildings and classrooms|Edificios y aulas|Bâtiments et salles|المباني والقاعات|Корпуса и аудитории|Ғимараттар мен аудиториялар|Gebäude und Räume|건물 및 강의실|建物と教室|Prédios e salas
Sixteen views|16 vistas|16 panoramas|١٦ إطلالة|16 видов|16 көрініс|16 Ansichten|16경|16の風景|16 vistas
16 viewpoints|16 miradores|16 points de vue|١٦ نقطة مشاهدة|16 обзорных точек|16 шолу орны|16 Aussichtspunkte|전망 명소 16곳|展望スポット16か所|16 mirantes
Twelve Campus Views|12 vistas del campus|12 vues du campus|١٢ مشهداً من الحرم|12 видов кампуса|Кампустың 12 көрінісі|12 Campusansichten|캠퍼스 12경|キャンパス十二景|12 vistas do campus
3 walks · 12 letters|3 paseos · 12 cartas|3 balades · 12 lettres|٣ جولات · ١٢ رسالة|3 маршрута · 12 писем|3 бағыт · 12 хат|3 Wege · 12 Briefe|산책로 3개 · 편지 12통|散歩道3本・手紙12通|3 passeios · 12 cartas
Visit options|Opciones de visita|Options de visite|خيارات الزيارة|Параметры прогулки|Серуен баптаулары|Besuchsoptionen|방문 옵션|見学オプション|Opções de visita
Choose avatar|Elegir avatar|Choisir un avatar|اختر شخصيتك|Выбрать аватар|Аватар таңдау|Avatar wählen|아바타 선택|アバターを選択|Escolher avatar
Duke Kunshan University|Universidad Duke Kunshan|Université Duke Kunshan|جامعة ديوك كونشان|Университет Дьюка в Куньшане|Дьюк Куньшань университеті|Duke Kunshan University|듀크 쿤산 대학교|昆山デューク大学|Universidade Duke Kunshan
Change language|Cambiar idioma|Changer de langue|تغيير اللغة|Сменить язык|Тілді өзгерту|Sprache ändern|언어 변경|言語を変更|Alterar idioma
Back|Volver|Retour|رجوع|Назад|Артқа|Zurück|뒤로|戻る|Voltar
Back to campus|Volver al campus|Retour au campus|العودة إلى الحرم|В кампус|Кампусқа оралу|Zurück zum Campus|캠퍼스로 돌아가기|キャンパスに戻る|Voltar ao campus
Opening campus…|Abriendo el campus…|Ouverture du campus…|جارٍ فتح الحرم…|Загрузка кампуса…|Кампус ашылуда…|Campus wird geladen…|캠퍼스 여는 중…|読み込み中…|Abrindo o campus…
Exploration|Exploración|Exploration|الاستكشاف|Исследование|Зерттеу|Erkundung|탐색|探索|Exploração
Background music|Música de fondo|Musique de fond|موسيقى الخلفية|Фоновая музыка|Фондық музыка|Hintergrundmusik|배경 음악|BGM|Música de fundo
Profile and progress|Perfil y progreso|Profil et progression|الملف والتقدم|Профиль и прогресс|Профиль және жетістік|Profil und Fortschritt|프로필 및 진행도|プロフィールと進捗|Perfil e progresso
Lighting|Iluminación|Éclairage|الإضاءة|Освещение|Жарық|Beleuchtung|조명|照明|Iluminação
View|Vista|Vue|العرض|Вид|Көрініс|Ansicht|시점|視点|Visão
Reduce motion|Reducir movimiento|Réduire les animations|تقليل الحركة|Меньше движения|Қозғалысты азайту|Bewegung reduzieren|동작 줄이기|視差効果を減らす|Reduzir movimento
New game|Nueva partida|Nouvelle partie|لعبة جديدة|Новая игра|Жаңа ойын|Neues Spiel|새 게임|ニューゲーム|Novo jogo
Online profile|Perfil en línea|Profil en ligne|الملف الإلكتروني|Онлайн-профиль|Онлайн профиль|Onlineprofil|온라인 프로필|オンラインプロフィール|Perfil online
Import guest copy|Importar partida de invitado|Importer la partie invité|استيراد نسخة الضيف|Импорт данных гостя|Қонақ көшірмесін жүктеу|Gastdaten importieren|게스트 데이터 가져오기|ゲストデータを読み込む|Importar dados de visitante
Environment|Entorno|Environnement|البيئة|Окружение|Орта|Umgebung|환경|環境|Ambiente
Time of day|Hora del día|Heure|وقت اليوم|Время суток|Тәулік уақыты|Tageszeit|시간대|時間帯|Hora do dia
Sound|Sonido|Son|الصوت|Звук|Дыбыс|Ton|소리|サウンド|Som
Accessibility & controls|Accesibilidad y controles|Accessibilité et commandes|تسهيلات الاستخدام والتحكم|Доступность и управление|Қолжетімділік және басқару|Bedienungshilfen und Steuerung|접근성 및 조작|アクセシビリティと操作|Acessibilidade e controles
Graphics|Gráficos|Graphismes|الرسومات|Графика|Графика|Grafik|그래픽|グラフィック|Gráficos
Weather|Clima|Météo|الطقس|Погода|Ауа райы|Wetter|날씨|天気|Clima
Season|Estación|Saison|الفصل|Время года|Жыл мезгілі|Jahreszeit|계절|季節|Estação
Map|Mapa|Plan|الخريطة|Карта|Карта|Karte|지도|地図|Mapa
Notices|Avisos|Annonces|الإعلانات|Объявления|Хабарландырулар|Hinweise|공지|お知らせ|Avisos
Interact|Interactuar|Interagir|تفاعل|Действие|Әрекет|Interagieren|상호작용|調べる|Interagir
Jump|Saltar|Sauter|قفز|Прыжок|Секіру|Springen|점프|ジャンプ|Pular
Dash|Correr|Sprinter|اندفاع|Рывок|Серпілу|Sprint|질주|ダッシュ|Correr
Above|Desde arriba|Vue du haut|من الأعلى|Сверху|Жоғарыдан|Von oben|위에서|俯瞰|Do alto
Follow|Seguir|Suivre|متابعة|Следовать|Ілесу|Folgen|따라가기|追従|Seguir
Walk|Caminar|Marcher|مشي|Пешком|Жаяу|Gehen|걷기|歩く|Andar
Board|Patineta|Skate|لوح التزلج|Скейт|Скейт|Skaten|보드|ボード|Skate
Garden axis|Eje del jardín|Allée du jardin|محور الحديقة|Аллея сада|Бақ аллеясы|Gartenachse|정원 중앙로|庭園の中央通り|Alameda do jardim
SOLO EXPLORATION|EXPLORACIÓN INDIVIDUAL|EXPLORATION SOLO|استكشاف فردي|ПРОГУЛКА В ОДИНОЧКУ|ЖЕКЕ СЕРУЕН|SOLOTOUR|혼자 탐색|ひとりで探索|EXPLORAÇÃO SOLO
Garden daylight|Jardín de día|Jardin de jour|الحديقة نهاراً|Сад днём|Күндізгі бақ|Garten bei Tag|낮의 정원|昼の庭園|Jardim de dia
First Footsteps|Primeros pasos|Premiers pas|الخطوات الأولى|Первые шаги|Алғашқы қадамдар|Erste Schritte|첫걸음|はじめの一歩|Primeiros passos
Ask the South Gate guard for directions|Pregunta al guardia de la puerta sur|Demandez votre chemin au garde de la porte sud|اسأل حارس البوابة الجنوبية عن الطريق|Спросите дорогу у охранника южных ворот|Оңтүстік қақпа күзетшісінен жол сұраңыз|Am Südtor nach dem Weg fragen|남문 경비원에게 길 묻기|南門の警備員に道を聞く|Peça orientações ao guarda do portão sul
Resume|Continuar|Reprendre|استئناف|Продолжить|Жалғастыру|Fortsetzen|계속|再開|Continuar
Choose a place to create a walking route|Elige un lugar para trazar una ruta a pie|Choisissez un lieu pour tracer un itinéraire à pied|اختر مكاناً لإنشاء مسار مشي|Выберите место для пешего маршрута|Жаяу бағыт құру үшін орынды таңдаңыз|Ort für eine Fußroute auswählen|도보 경로를 만들 장소 선택|目的地を選んで徒歩ルートを表示|Escolha um local para traçar uma rota a pé
You|Tú|Vous|أنت|Вы|Сіз|Du|나|現在地|Você
Entrance|Entrada|Entrée|المدخل|Вход|Кіреберіс|Eingang|입구|入口|Entrada
Destination|Destino|Destination|الوجهة|Цель|Мақсат|Ziel|목적지|目的地|Destino
Campus view|Vista del campus|Vue du campus|إطلالة على الحرم|Вид кампуса|Кампус көрінісі|Campusansicht|캠퍼스 풍경|キャンパスの風景|Vista do campus
Walkers and cyclists · Local simulation|Peatones y ciclistas simulados|Piétons et vélos simulés|محاكاة المشاة والدراجات|Прохожие и велосипеды|Жаяулар мен велосипедшілер|Simulierter Fuß- und Radverkehr|보행자 및 자전거 시뮬레이션|歩行者と自転車のシミュレーション|Pedestres e ciclistas simulados
Shanghai time|Hora de Shanghái|Heure de Shanghai|توقيت شنغهاي|Время Шанхая|Шанхай уақыты|Shanghai-Zeit|상하이 시간|上海時間|Hora de Xangai
Original neutral|Luz neutra|Lumière neutre|إضاءة محايدة|Нейтральный свет|Бейтарап жарық|Neutrales Licht|기본 조명|標準の光|Luz neutra
Dawn mist|Niebla al amanecer|Brume de l’aube|ضباب الفجر|Утренний туман|Таңғы тұман|Morgennebel|새벽 안개|朝もや|Névoa ao amanhecer
Midday shade|Sombra al mediodía|Ombre de midi|ظل الظهيرة|Полуденная тень|Түскі көлеңке|Mittagsschatten|한낮의 그늘|昼の木陰|Sombra ao meio-dia
Golden hour|Hora dorada|Heure dorée|الساعة الذهبية|Золотой час|Алтын сағат|Goldene Stunde|골든 아워|夕映え|Hora dourada
Night walk|Paseo nocturno|Balade nocturne|جولة ليلية|Ночная прогулка|Түнгі серуен|Nachtspaziergang|밤 산책|夜の散歩|Passeio noturno
Mute all|Silenciar todo|Tout couper|كتم الكل|Без звука|Дыбысты өшіру|Alles stummschalten|모두 음소거|すべて消音|Silenciar tudo
Sound captions|Subtítulos de sonido|Sous-titres sonores|وصف الأصوات|Субтитры звуков|Дыбыс сипаттамасы|Geräuschuntertitel|소리 자막|音声字幕|Legendas sonoras
Left-handed controls|Modo zurdo|Mode gaucher|التحكم باليد اليسرى|Для левшей|Солақай режимі|Linkshändermodus|왼손 모드|左利き用操作|Modo canhoto
High contrast and solid panels|Alto contraste y paneles opacos|Contraste élevé et panneaux opaques|تباين عالٍ ولوحات معتمة|Высокий контраст и непрозрачные панели|Жоғары контраст пен тұтас тақталар|Hoher Kontrast und deckende Flächen|고대비 및 불투명 패널|高コントラストと不透明パネル|Alto contraste e painéis opacos
Larger text|Texto grande|Texte agrandi|نص أكبر|Крупный текст|Үлкен мәтін|Größerer Text|큰 글씨|文字を大きくする|Texto maior
Rebind interaction key|Cambiar tecla de interacción|Changer la touche d’action|تغيير مفتاح التفاعل|Изменить клавишу действия|Әрекет пернесін өзгерту|Aktionstaste ändern|상호작용 키 변경|操作キーの変更|Alterar tecla de interação
Adaptive quality|Calidad adaptable|Qualité adaptative|جودة تكيفية|Автонастройка качества|Бейімделгіш сапа|Adaptive Qualität|자동 화질|自動画質|Qualidade adaptativa
High definition|Alta definición|Haute définition|دقة عالية|Высокое качество|Жоғары сапа|Hohe Auflösung|고화질|高画質|Alta definição
Economy graphics|Modo de ahorro|Mode économie|وضع التوفير|Экономный режим|Үнемдеу режимі|Sparmodus|절약 모드|省電力モード|Modo econômico
音乐|Music|Música|Musique|الموسيقى|Музыка|Музыка|Musik|음악|音楽|Música
Ambience|Ambiente|Ambiance|الأصوات المحيطة|Окружение|Орта дыбысы|Umgebung|환경음|環境音|Ambiente
Footsteps|Pasos|Pas|الخطوات|Шаги|Қадамдар|Schritte|발소리|足音|Passos
Feedback|Sonidos de respuesta|Sons d’interface|أصوات التفاعل|Отклик|Кері байланыс|Rückmeldung|피드백|操作音|Resposta sonora
Restore defaults|Restablecer valores|Réglages par défaut|استعادة الإعدادات الافتراضية|Вернуть настройки по умолчанию|Бастапқы баптаулар|Standardwerte wiederherstellen|기본값 복원|初期設定に戻す|Restaurar padrões
Clear|Despejado|Ciel dégagé|صحو|Ясно|Ашық|Klar|맑음|晴れ|Céu limpo
Cloudy|Nublado|Nuageux|غائم|Облачно|Бұлтты|Bewölkt|흐림|曇り|Nublado
Light rain|Lluvia ligera|Pluie fine|مطر خفيف|Небольшой дождь|Сіркіреме жаңбыр|Leichter Regen|약한 비|小雨|Chuva fraca
Heavy rain|Lluvia intensa|Forte pluie|مطر غزير|Ливень|Нөсер|Starkregen|폭우|大雨|Chuva forte
After rain|Tras la lluvia|Après la pluie|بعد المطر|После дождя|Жаңбырдан кейін|Nach dem Regen|비 온 뒤|雨上がり|Após a chuva
Fog|Niebla|Brouillard|ضباب|Туман|Тұман|Nebel|안개|霧|Névoa
Simulated cycle|Ciclo simulado|Cycle simulé|دورة محاكاة|Смена погоды|Ауа райы айналымы|Wetterwechsel|날씨 순환|天候の変化|Ciclo simulado
Calendar|Calendario|Calendrier|التقويم|Календарь|Күнтізбе|Kalender|달력|カレンダー|Calendário
Spring blossom|Floración de primavera|Fleurs de printemps|أزهار الربيع|Весеннее цветение|Көктемгі гүлдер|Frühlingsblüte|봄꽃|春の花|Flores da primavera
Summer green|Verde de verano|Verdure d’été|خضرة الصيف|Летняя зелень|Жазғы жасыл желек|Sommergrün|여름 녹음|夏の緑|Verde de verão
Golden autumn|Otoño dorado|Automne doré|الخريف الذهبي|Золотая осень|Алтын күз|Goldener Herbst|황금빛 가을|黄金の秋|Outono dourado
Winter branches|Ramas de invierno|Branches d’hiver|أغصان الشتاء|Зимние ветви|Қысқы бұтақтар|Winterzweige|겨울 나뭇가지|冬の枝|Galhos de inverno
Today on campus|Hoy en el campus|Aujourd’hui sur le campus|اليوم في الحرم|Сегодня в кампусе|Бүгін кампуста|Heute auf dem Campus|오늘의 캠퍼스|今日のキャンパス|Hoje no campus
Offline campus guides|Guías sin conexión|Guides hors ligne|أدلة دون اتصال|Офлайн-гиды|Офлайн нұсқаулықтар|Offlineführer|오프라인 안내|オフラインガイド|Guias offline
Find buildings and services|Buscar edificios y servicios|Trouver bâtiments et services|البحث عن مبانٍ وخدمات|Найти здания и службы|Ғимараттар мен қызметтерді табу|Gebäude und Dienste finden|건물 및 서비스 찾기|建物やサービスを探す|Buscar prédios e serviços
Browse clubs and local content|Ver clubes y contenido local|Clubs et contenus locaux|تصفح الأندية والمحتوى المحلي|Клубы и местные материалы|Клубтар мен жергілікті материалдар|Clubs und lokale Inhalte|동아리와 로컬 콘텐츠 보기|サークルとローカル情報を見る|Ver clubes e conteúdo local
Save the current campus view|Guardar esta vista|Enregistrer cette vue|حفظ المنظر الحالي|Сохранить вид|Көріністі сақтау|Ansicht speichern|현재 풍경 저장|現在の景色を保存|Salvar esta vista
Campus entrances|Entradas del campus|Entrées du campus|مداخل الحرم|Входы в кампус|Кампус кіреберістері|Campuseingänge|캠퍼스 출입구|キャンパス入口|Entradas do campus
Study spaces|Salas de estudio|Espaces d’étude|أماكن الدراسة|Места для учёбы|Оқу орындары|Lernräume|학습 공간|学習スペース|Espaços de estudo
Club directory|Directorio de clubes|Liste des clubs|دليل الأندية|Список клубов|Клубтар тізімі|Clubverzeichnis|동아리 목록|サークル一覧|Lista de clubes
Campus events|Eventos del campus|Événements du campus|فعاليات الحرم|События кампуса|Кампус іс-шаралары|Campusveranstaltungen|캠퍼스 행사|学内イベント|Eventos do campus
Channels|Canales|Canaux|القنوات|Каналы|Арналар|Kanäle|채널|チャンネル|Canais
Today’s events|Agenda de hoy|Au programme aujourd’hui|فعاليات اليوم|События сегодня|Бүгінгі іс-шаралар|Heutiges Programm|오늘의 행사|本日の予定|Agenda de hoje
Find groups and organizers|Buscar grupos y organizadores|Groupes et organisateurs|البحث عن مجموعات ومنظمين|Группы и организаторы|Топтар мен ұйымдастырушылар|Gruppen und Veranstalter finden|모임 및 주최자 찾기|団体や主催者を探す|Buscar grupos e organizadores
Enter topic channels|Abrir canales temáticos|Voir les canaux thématiques|فتح قنوات المواضيع|Тематические каналы|Тақырыптық арналар|Themenkanäle öffnen|주제별 채널 열기|トピック別チャンネルへ|Abrir canais temáticos
Edit your profile|Editar perfil|Modifier le profil|تعديل الملف الشخصي|Изменить профиль|Профильді өңдеу|Profil bearbeiten|프로필 수정|プロフィールを編集|Editar perfil
Offline community|Comunidad sin conexión|Communauté hors ligne|المجتمع دون اتصال|Сообщество офлайн|Офлайн қауымдастық|Community im Offlinemodus|오프라인 커뮤니티|オフラインのコミュニティ|Comunidade offline
Browse clubs, save questions and open local posts|Explora clubes, guarda preguntas y abre publicaciones locales|Consultez les clubs, enregistrez vos questions et lisez les publications locales|تصفح الأندية واحفظ الأسئلة وافتح المنشورات المحلية|Смотрите клубы, сохраняйте вопросы и читайте локальные записи|Клубтарды қарап, сұрақтарды сақтап, жергілікті жазбаларды ашыңыз|Clubs ansehen, Fragen speichern und lokale Beiträge öffnen|동아리 보기, 질문 저장 및 로컬 게시물 열기|サークルの閲覧、質問の保存、端末内の投稿の表示|Explore clubes, salve perguntas e abra publicações locais
My records|Mis registros|Mes données|سجلاتي|Мои записи|Жазбаларым|Meine Einträge|내 기록|マイ記録|Meus registros
Device bookmarks|Marcadores locales|Favoris locaux|إشارات الجهاز|Закладки устройства|Құрылғы бетбелгілері|Lokale Lesezeichen|기기 북마크|端末のブックマーク|Favoritos locais
Plans & saved|Planes y guardados|Projets et favoris|الخطط والمحفوظات|Планы и избранное|Жоспарлар мен сақталғандар|Pläne und Favoriten|계획 및 저장 항목|予定と保存済み|Planos e favoritos
Passport|Pasaporte|Passeport|جواز السفر|Паспорт|Төлқұжат|Pass|여권|パスポート|Passaporte
Journey progress|Progreso|Progression|تقدم الرحلة|Прогресс|Сапар барысы|Fortschritt|진행도|進捗|Progresso
Completed|Completado|Terminé|مكتمل|Выполнено|Орындалды|Erledigt|완료|完了|Concluído
Begin quest|Iniciar misión|Démarrer la mission|ابدأ المهمة|Начать задание|Тапсырманы бастау|Aufgabe starten|퀘스트 시작|クエスト開始|Iniciar missão
Stops|Paradas|Étapes|المحطات|Остановки|Аялдамалар|Stationen|경유지|立ち寄り先|Paradas
Camera|Cámara|Appareil photo|الكاميرا|Камера|Камера|Kamera|카메라|カメラ|Câmera
Instructions|Instrucciones|Instructions|التعليمات|Инструкции|Нұсқаулық|Anleitung|안내|使い方|Instruções
Camera and movement|Cámara y movimiento|Caméra et déplacements|الكاميرا والحركة|Камера и движение|Камера мен қозғалыс|Kamera und Bewegung|카메라 및 이동|カメラと移動|Câmera e movimento
Character poses|Poses del personaje|Poses du personnage|وضعيات الشخصية|Позы персонажа|Кейіпкер қалыптары|Figurenposen|캐릭터 포즈|キャラクターのポーズ|Poses do personagem
Atlas|Atlas|Atlas|الأطلس|Атлас|Атлас|Atlas|지도책|地図帳|Atlas
Return|Volver|Retour|رجوع|Вернуться|Оралу|Zurück|돌아가기|戻る|Voltar
Auto tour|Recorrido automático|Visite automatique|جولة تلقائية|Автотур|Автоматты тур|Automatische Tour|자동 투어|自動ツアー|Passeio automático
Pause|Pausa|Pause|إيقاف مؤقت|Пауза|Кідірту|Pause|일시 정지|一時停止|Pausa
Walk here|Caminar hasta aquí|Marcher jusqu’ici|امشِ إلى هنا|Идти сюда|Осында келу|Hierher gehen|여기로 걷기|ここへ歩く|Caminhar até aqui
Photo|Foto|Photo|صورة|Фото|Фото|Foto|사진|写真|Foto
Previous|Anterior|Précédent|السابق|Назад|Алдыңғы|Zurück|이전|前へ|Anterior
Next|Siguiente|Suivant|التالي|Далее|Келесі|Weiter|다음|次へ|Próximo
个人资料|My profile|Mi perfil|Mon profil|ملفي الشخصي|Мой профиль|Менің профилім|Mein Profil|내 프로필|マイプロフィール|Meu perfil
显示名称|Display name|Nombre visible|Nom affiché|الاسم المعروض|Отображаемое имя|Көрсетілетін ат|Anzeigename|표시 이름|表示名|Nome de exibição
个人简介|About me|Sobre mí|À propos de moi|نبذة عني|О себе|Өзім туралы|Über mich|자기소개|自己紹介|Sobre mim
你喜欢做什么？|What are you into?|¿Qué te gusta hacer?|Qu’est-ce qui vous passionne ?|ما اهتماماتك؟|Чем вы увлекаетесь?|Неге қызығасыз?|Was interessiert dich?|무엇을 좋아하세요?|好きなことは何ですか？|Do que você gosta?
兴趣爱好|My interests|Mis intereses|Mes centres d’intérêt|اهتماماتي|Мои интересы|Қызығушылықтарым|Meine Interessen|내 관심사|興味のあること|Meus interesses
游戏开发|Game dev|Desarrollo de videojuegos|Création de jeux vidéo|تطوير الألعاب|Разработка игр|Ойын әзірлеу|Spieleentwicklung|게임 개발|ゲーム開発|Desenvolvimento de jogos
学习小组|Study groups|Grupos de estudio|Groupes d’étude|مجموعات الدراسة|Учебные группы|Оқу топтары|Lerngruppen|스터디 모임|勉強会|Grupos de estudo
乒乓球|Table tennis|Tenis de mesa|Tennis de table|تنس الطاولة|Настольный теннис|Үстел теннисі|Tischtennis|탁구|卓球|Tênis de mesa
摄影|Photography|Fotografía|Photographie|التصوير|Фотография|Фотосурет|Fotografie|사진 촬영|写真撮影|Fotografia
设计|Design|Diseño|Design|التصميم|Дизайн|Дизайн|Design|디자인|デザイン|Design
保存资料|Save profile|Guardar perfil|Enregistrer le profil|حفظ الملف|Сохранить профиль|Профильді сақтау|Profil speichern|프로필 저장|プロフィールを保存|Salvar perfil
我的计划|My plans|Mis planes|Mon agenda|خططي|Мои планы|Жоспарларым|Meine Pläne|내 일정|マイ予定|Meus planos
退出活动|Leave|Salir|Quitter|مغادرة|Выйти|Шығу|Verlassen|나가기|参加を取り消す|Sair
暂无计划。前往社区加入体验活动吧。|No plans yet. Join a demo group from Social.|Aún no tienes planes. Únete a una actividad de prueba en Comunidad.|Aucune activité prévue. Rejoignez un groupe de démonstration dans Communauté.|لا خطط بعد. انضم إلى نشاط تجريبي في المجتمع.|Планов пока нет. Выберите пробное мероприятие в сообществе.|Әзірге жоспар жоқ. Қауымдастықтан сынақ іс-шарасын таңдаңыз.|Noch keine Pläne. Nimm in der Community an einer Probeaktivität teil.|아직 일정이 없어요. 커뮤니티에서 체험 활동에 참여해 보세요.|予定はまだありません。コミュニティで体験イベントに参加しましょう。|Você ainda não tem planos. Participe de uma atividade de demonstração na comunidade.
浏览活动|Browse activities →|Ver actividades|Voir les activités|تصفح الأنشطة|Посмотреть мероприятия|Іс-шараларды көру|Aktivitäten ansehen|활동 둘러보기|イベントを見る|Ver atividades
校园工具|Campus tools|Herramientas del campus|Outils du campus|أدوات الحرم|Сервисы кампуса|Кампус құралдары|Campusdienste|캠퍼스 도구|学内ツール|Ferramentas do campus
校园论坛|Campus Forum|Foro del campus|Forum du campus|منتدى الحرم|Форум кампуса|Кампус форумы|Campusforum|캠퍼스 게시판|学内掲示板|Fórum do campus
我的聊天|My chats|Mis chats|Mes discussions|محادثاتي|Мои чаты|Чаттарым|Meine Chats|내 채팅|チャット|Minhas conversas
查找同学|Find people|Buscar estudiantes|Trouver des étudiants|البحث عن زملاء|Найти студентов|Студенттерді іздеу|Studierende finden|학생 찾기|学生を探す|Buscar estudantes
资料已保存在此设备。|Profile saved on this device.|Perfil guardado en este dispositivo.|Profil enregistré sur cet appareil.|حُفظ الملف على هذا الجهاز.|Профиль сохранён на устройстве.|Профиль осы құрылғыда сақталды.|Profil auf diesem Gerät gespeichert.|이 기기에 프로필을 저장했어요.|この端末にプロフィールを保存しました。|Perfil salvo neste dispositivo.
无法访问本地存储，资料未保存。|Storage unavailable. Profile was not saved.|No hay almacenamiento disponible. No se guardó el perfil.|Stockage indisponible. Profil non enregistré.|التخزين غير متاح. لم يُحفظ الملف.|Хранилище недоступно. Профиль не сохранён.|Сақтау орны қолжетімсіз. Профиль сақталмады.|Speicher nicht verfügbar. Profil nicht gespeichert.|저장 공간을 사용할 수 없어 프로필을 저장하지 못했어요.|ストレージが使えないため、保存できませんでした。|Armazenamento indisponível. Perfil não salvo.
个人空间|Your space|Tu espacio|Votre espace|مساحتك|Личное пространство|Жеке кеңістік|Dein Bereich|내 공간|マイスペース|Seu espaço
个人资料与工具|Profile and tools|Perfil y herramientas|Profil et outils|الملف والأدوات|Профиль и инструменты|Профиль мен құралдар|Profil und Werkzeuge|프로필 및 도구|プロフィールとツール|Perfil e ferramentas
管理校园资料、查看近期计划，快速访问 DKU Online 的其他功能。|Your campus identity, upcoming plans, and shortcuts to the rest of DKU Online.|Gestiona tu perfil, consulta tus planes y accede a otras funciones de DKU Online.|Gérez votre profil, consultez votre agenda et accédez aux autres services de DKU Online.|أدر ملفك وراجع خططك وانتقل إلى خدمات DKU Online الأخرى.|Управляйте профилем, просматривайте планы и открывайте другие разделы DKU Online.|Профиліңізді басқарыңыз, жоспарларыңызды қарап, DKU Online қызметтеріне өтіңіз.|Verwalte dein Profil, sieh dir deine Pläne an und öffne weitere Bereiche von DKU Online.|프로필과 일정을 관리하고 DKU Online의 다른 기능을 이용하세요.|プロフィールや今後の予定を確認し、DKU Online の各機能にアクセスできます。|Gerencie seu perfil, consulte sua agenda e acesse outras áreas do DKU Online.
非官方原型。资料和活动记录只保存在当前浏览器。|Unofficial prototype · Profile details and activity stay in this browser.|Prototipo no oficial. Tu perfil y actividad solo se guardan en este navegador.|Prototype non officiel. Vos données et activités restent dans ce navigateur.|نموذج تجريبي غير رسمي. تبقى بياناتك وأنشطتك في هذا المتصفح فقط.|Неофициальный прототип. Профиль и действия хранятся только в этом браузере.|Бейресми прототип. Профиль мен әрекеттер тек осы браузерде сақталады.|Inoffizieller Prototyp. Profil und Aktivitäten bleiben in diesem Browser.|비공식 시제품입니다. 프로필과 활동은 이 브라우저에만 저장됩니다.|非公式の試作版です。プロフィールと活動履歴はこのブラウザにのみ保存されます。|Protótipo não oficial. Seu perfil e suas atividades ficam apenas neste navegador.
当前设备|This device|Este dispositivo|Cet appareil|هذا الجهاز|Это устройство|Осы құрылғы|Dieses Gerät|이 기기|この端末|Este dispositivo
访客|Guest|Invitado|Invité|ضيف|Гость|Қонақ|Gast|게스트|ゲスト|Visitante
项目账号|Project account|Cuenta de DKU Online|Compte DKU Online|حساب DKU Online|Аккаунт DKU Online|DKU Online аккаунты|DKU Online-Konto|DKU Online 계정|DKU Online アカウント|Conta do DKU Online
本地用户名|Local name|Usuario local|Nom d’utilisateur local|اسم المستخدم المحلي|Локальное имя|Жергілікті есім|Lokaler Benutzername|로컬 사용자 이름|端末上のユーザー名|Nome de usuário local
本地密码，至少 10 个字符|Local passphrase, 10+ characters|Contraseña local (mín. 10 caracteres)|Mot de passe local (10 caractères min.)|كلمة مرور محلية من 10 أحرف على الأقل|Локальный пароль (от 10 символов)|Жергілікті құпиясөз (кемі 10 таңба)|Lokales Passwort (mind. 10 Zeichen)|로컬 비밀번호(10자 이상)|端末用パスワード（10文字以上）|Senha local (mín. 10 caracteres)
创建独立玩家档案|Create a separate player|Crear otro perfil de jugador|Créer un profil de joueur distinct|إنشاء ملف لاعب مستقل|Создать отдельный профиль|Жеке ойыншы профилін жасау|Separates Spielerprofil erstellen|별도 플레이어 프로필 만들기|別のプレイヤーを作成|Criar outro perfil de jogador
解锁本地档案|Unlock local player|Desbloquear perfil local|Déverrouiller le profil local|فتح ملف اللاعب المحلي|Разблокировать локальный профиль|Жергілікті профильді ашу|Lokales Profil entsperren|로컬 프로필 잠금 해제|端末のプロフィールを解除|Desbloquear perfil local
锁定并返回访客模式|Lock and return to guest|Bloquear y volver al modo invitado|Verrouiller et revenir en mode invité|قفل والعودة لوضع الضيف|Заблокировать и войти как гость|Құлыптап, қонақ режиміне оралу|Sperren und zum Gastmodus wechseln|잠그고 게스트로 돌아가기|ロックしてゲストに戻る|Bloquear e voltar ao modo visitante
访客数据仍保存在这里。新玩家将从空白手记开始。|Guest data stays here. A new player starts with a blank journal.|Los datos de invitado se conservan aquí. Cada jugador nuevo empieza con un diario vacío.|Les données invité restent ici. Chaque nouveau joueur commence avec un journal vide.|تبقى بيانات الضيف هنا. يبدأ اللاعب الجديد بيوميات فارغة.|Данные гостя останутся здесь. У нового игрока будет пустой дневник.|Қонақ деректері осында қалады. Жаңа ойыншы бос күнделіктен бастайды.|Gastdaten bleiben hier. Neue Spieler starten mit einem leeren Tagebuch.|게스트 데이터는 유지되며 새 플레이어는 빈 일지로 시작합니다.|ゲストのデータはここに残ります。新しいプレイヤーは空の日誌から始まります。|Os dados de visitante ficam aqui. Cada novo jogador começa com um diário em branco.
已启用本地保存|Device saving enabled|Guardado local activado|Enregistrement local activé|الحفظ على الجهاز مفعّل|Сохранение на устройстве включено|Құрылғыға сақтау қосулы|Lokales Speichern aktiviert|기기 저장 사용 중|端末への保存は有効です|Salvamento local ativado
请检查用户名、密码或版本后重试。|Check your identity, passphrase or version and try again.|Comprueba tu usuario, contraseña o versión e inténtalo de nuevo.|Vérifiez votre identifiant, votre mot de passe ou la version, puis réessayez.|تحقق من اسم المستخدم وكلمة المرور والإصدار ثم أعد المحاولة.|Проверьте имя, пароль и версию и повторите попытку.|Атыңызды, құпиясөзіңізді және нұсқаны тексеріп, қайталаңыз.|Prüfe Benutzername, Passwort und Version und versuche es erneut.|사용자 이름, 비밀번호 또는 버전을 확인하고 다시 시도하세요.|ユーザー名、パスワード、バージョンを確認して再試行してください。|Confira o usuário, a senha ou a versão e tente novamente.
服务器暂时离线，仍可继续探索校园。|Project server offline. You can still explore.|El servidor está desconectado. Puedes seguir explorando el campus.|Le serveur est hors ligne. Vous pouvez continuer à explorer le campus.|الخادم غير متصل. يمكنك مواصلة استكشاف الحرم.|Сервер недоступен. Можно продолжать прогулку.|Сервер желіде емес. Кампусты аралай беруге болады.|Der Server ist offline. Du kannst den Campus weiter erkunden.|서버가 오프라인입니다. 캠퍼스 탐색은 계속할 수 있어요.|サーバーはオフラインですが、キャンパスの探索は続けられます。|O servidor está offline. Você pode continuar explorando o campus.
切换光照|Change lighting|Cambiar iluminación|Changer l’éclairage|تغيير الإضاءة|Сменить освещение|Жарықты өзгерту|Beleuchtung wechseln|조명 변경|照明を切り替える|Alterar iluminação
切换视角|Switch camera view|Cambiar perspectiva|Changer de point de vue|تبديل زاوية الرؤية|Сменить ракурс|Көру бұрышын ауыстыру|Kameraperspektive wechseln|시점 전환|視点を切り替える|Mudar perspectiva
返回起点|Return to starting point|Volver al punto de partida|Revenir au point de départ|العودة إلى نقطة البداية|Вернуться в начало маршрута|Бастапқы орынға оралу|Zum Startpunkt zurückkehren|시작 지점으로 돌아가기|スタート地点に戻る|Voltar ao ponto de partida
选择 JSON 存档|Choose a JSON save file|Elegir partida en formato JSON|Choisir une sauvegarde JSON|اختر ملف حفظ بصيغة JSON|Выбрать сохранение JSON|JSON сақтау файлын таңдау|JSON-Spielstand auswählen|JSON 저장 파일 선택|JSON 形式のセーブデータを選択|Escolher arquivo de progresso JSON
{scene} · {avatar} · 收藏 {saved} 项 · 计划 {plans} 项|{scene} · {avatar} · Saved items: {saved} · Plans: {plans}|{scene} · {avatar} · Favoritos: {saved} · Planes: {plans}|{scene} · {avatar} · Favoris : {saved} · Projets : {plans}|{scene} · {avatar} · المحفوظات: {saved} · الخطط: {plans}|{scene} · {avatar} · Сохранено: {saved} · Планы: {plans}|{scene} · {avatar} · Сақталғаны: {saved} · Жоспарлар: {plans}|{scene} · {avatar} · Gespeichert: {saved} · Pläne: {plans}|{scene} · {avatar} · 저장 항목 {saved}개 · 일정 {plans}개|{scene} · {avatar} · 保存済み {saved}件 · 予定 {plans}件|{scene} · {avatar} · Itens salvos: {saved} · Planos: {plans}
无法读取本地手记，已保留原数据。|Local journal unavailable. Original retained.|No se pudo leer el diario local. Se conserva el original.|Journal local inaccessible. L’original est conservé.|تعذّر فتح اليوميات المحلية. احتُفظ بالأصل.|Дневник недоступен. Исходные данные сохранены.|Күнделік ашылмады. Түпнұсқа сақталды.|Lokales Tagebuch nicht verfügbar. Das Original bleibt erhalten.|로컬 일지를 열 수 없습니다. 원본은 유지됩니다.|端末の日誌を開けません。元のデータは保持されています。|Diário local indisponível. O original foi mantido.
行走|Move|Moverse|Se déplacer|تحرك|Идти|Жүру|Bewegen|이동|移動|Mover
奔跑|Run|Correr|Courir|ركض|Бег|Жүгіру|Rennen|달리기|走る|Correr
拍照|Take a photo|Hacer una foto|Prendre une photo|التقاط صورة|Сделать снимок|Суретке түсіру|Foto aufnehmen|사진 찍기|写真を撮る|Tirar foto
拖动转向，双指缩放，轻点罗盘回正。把摇杆推到底即可奔跑。|Drag to look around, pinch to zoom and tap the compass to reset your view. Push the stick to the edge to run.|Arrastra para mirar alrededor, pellizca para ajustar el zoom y toca la brújula para volver a la vista inicial. Lleva el joystick al borde para correr.|Faites glisser pour regarder autour de vous, pincez pour zoomer et touchez la boussole pour recentrer la vue. Poussez le joystick à fond pour courir.|اسحب لتغيير اتجاه النظر، واستخدم إصبعين للتكبير والتصغير، واضغط على البوصلة لإعادة ضبط المنظور. ادفع عصا التحكم إلى أقصاها للركض.|Проведите пальцем, чтобы осмотреться. Меняйте масштаб двумя пальцами, а для сброса вида коснитесь компаса. Для бега отклоните джойстик до упора.|Айналаға қарау үшін саусақпен сырғытыңыз. Екі саусақпен масштабты өзгертіңіз. Бастапқы көрініске оралу үшін компасты түртіңіз. Жүгіру үшін джойстикті шетіне дейін жылжытыңыз.|Ziehe zum Umschauen, zoome mit zwei Fingern und tippe zum Zurücksetzen der Ansicht auf den Kompass. Schiebe den Stick zum Rennen bis zum Rand.|드래그해 둘러보고 두 손가락으로 확대하거나 축소하세요. 나침반을 누르면 시점이 초기화됩니다. 조이스틱을 끝까지 밀면 달립니다.|ドラッグで視点を変え、ピンチで拡大・縮小します。コンパスをタップすると視点が戻ります。スティックを端まで倒すと走れます。|Arraste para olhar ao redor, use dois dedos para ajustar o zoom e toque na bússola para restaurar a vista. Empurre o controle até a borda para correr.
心情与动作|Express|Gestos y emociones|Gestes et émotions|التعابير والحركات|Эмоции и жесты|Көңіл күй мен қимылдар|Gesten und Gefühle|감정 및 동작|表情としぐさ|Gestos e emoções
白花发夹 · 湖绿针织衫|Blossom clip · Jade knit|Horquilla de flor · Suéter verde jade|Barrette fleurie · Pull vert jade|مشبك زهرة · كنزة خضراء|Заколка с цветком · Нефритовый свитер|Гүлді шаш қыстырғыш · Жасыл жемпір|Blütenspange · Jadegrüner Pullover|꽃핀 · 옥색 니트|花の髪留め・翡翠色のニット|Presilha de flor · Suéter verde-jade
编发 · 胶片相机|Braid · Film camera|Trenza · Cámara analógica|Tresse · Appareil argentique|ضفيرة · كاميرا فيلم|Коса · Плёночный фотоаппарат|Бұрым · Үлдірлі фотоаппарат|Zopf · Analogkamera|땋은 머리 · 필름 카메라|三つ編み・フィルムカメラ|Trança · Câmera analógica
琥珀发带 · 金边手记|Amber ribbon · Journal|Lazo ámbar · Diario|Ruban ambré · Carnet|شريط كهرماني · دفتر يوميات|Янтарная лента · Дневник|Кәріптас түсті таспа · Күнделік|Bernsteinfarbenes Band · Tagebuch|호박색 리본 · 일기장|琥珀色のリボン・手帳|Fita âmbar · Diário
银紫长发 · 雾蓝挎包|Lilac hair · Blue satchel|Pelo lila · Bolso azul|Cheveux lilas · Sac bleu|شعر بنفسجي فاتح · حقيبة زرقاء|Сиреневые волосы · Синяя сумка|Ақшыл күлгін шаш · Көк сөмке|Fliederfarbenes Haar · Blaue Tasche|연보라 머리 · 파란 가방|薄紫の髪・青いショルダーバッグ|Cabelo lilás · Bolsa azul
圆框眼镜 · 松绿背包|Round frames · Pine pack|Gafas redondas · Mochila verde pino|Lunettes rondes · Sac vert sapin|نظارة مستديرة · حقيبة ظهر خضراء|Круглые очки · Зелёный рюкзак|Дөңгелек көзілдірік · Жасыл рюкзак|Runde Brille · Tannengrüner Rucksack|둥근 안경 · 초록 배낭|丸眼鏡・深緑のリュック|Óculos redondos · Mochila verde-pinho
麦色侧分 · 赤陶画册|Wheat hair · Sketchbook|Pelo rubio · Cuaderno de dibujo|Cheveux blonds · Carnet de croquis|شعر أشقر · دفتر رسم|Светлые волосы · Альбом для рисования|Сары шаш · Сурет дәптері|Blondes Haar · Skizzenbuch|금발 · 스케치북|小麦色の髪・スケッチブック|Cabelo loiro · Caderno de desenho
切换到快速移动|Use fast travel|Activar desplazamiento rápido|Activer le déplacement rapide|تفعيل التنقل السريع|Включить быстрое перемещение|Жылдам қозғалуға ауысу|Schnelle Fortbewegung aktivieren|빠른 이동 사용|高速移動に切り替える|Ativar deslocamento rápido
切换到自然步行|Use natural walk|Caminar a ritmo normal|Marcher au pas normal|المشي بالسرعة العادية|Перейти на обычный шаг|Қалыпты жүріске ауысу|Normales Gehtempo verwenden|일반 걷기 사용|通常の歩行に戻す|Andar em ritmo normal
特写|Close-up|Primer plano|Gros plan|لقطة مقرّبة|Крупный план|Ірі план|Nahaufnahme|클로즈업|クローズアップ|Close
恢复视角|Restore view|Restablecer vista|Rétablir la vue|استعادة المنظور|Вернуть исходный вид|Көріністі қалпына келтіру|Ansicht zurücksetzen|시점 초기화|視点を戻す|Restaurar vista
结束预览|End preview|Finalizar vista previa|Fermer l’aperçu|إنهاء المعاينة|Закрыть предпросмотр|Алдын ала қарауды аяқтау|Vorschau beenden|미리보기 종료|プレビューを終了|Encerrar prévia
切换到校园实景|Use campus scenery|Usar el campus como fondo|Utiliser le campus en arrière-plan|استخدام الحرم كخلفية|Выбрать фон кампуса|Кампус көрінісін қолдану|Campus als Hintergrund|캠퍼스 배경 사용|キャンパスを背景にする|Usar o campus como fundo
校园猫咪动作|Campus cats · motions|Movimientos de los gatos del campus|Mouvements des chats du campus|حركات قطط الحرم|Движения кампусных котов|Кампус мысықтарының қимылдары|Bewegungen der Campuskatzen|캠퍼스 고양이 동작|キャンパス猫のしぐさ|Movimentos dos gatos do campus
查找地点、社团、人物或资源|Search places, clubs, people or resources|Buscar lugares, clubes, personas o recursos|Chercher un lieu, un club, une personne ou une ressource|ابحث عن أماكن أو أندية أو أشخاص أو موارد|Поиск мест, клубов, людей и ресурсов|Орындарды, клубтарды, адамдарды не ресурстарды іздеу|Orte, Clubs, Personen oder Ressourcen suchen|장소, 동아리, 사람 또는 자료 검색|場所・サークル・人物・資料を検索|Buscar locais, clubes, pessoas ou recursos
偏好设置|Preferences|Preferencias|Préférences|التفضيلات|Настройки|Баптаулар|Einstellungen|환경설정|環境設定|Preferências
拍照|Capture|Tomar foto|Prendre une photo|التقاط صورة|Сделать снимок|Суретке түсіру|Foto aufnehmen|사진 촬영|撮影|Tirar foto
寻找自习角落|Find Your Study Corner|Encuentra tu rincón de estudio|Trouvez votre coin d’étude|اعثر على ركنك للدراسة|Найдите место для учёбы|Оқуға ыңғайлы орын табыңыз|Finde deinen Lernplatz|나만의 공부 공간 찾기|自分に合う学習場所を探す|Encontre seu canto de estudo
课堂之外|Beyond the Classroom|Más allá del aula|Au-delà des cours|خارج قاعة الدراسة|Вне аудитории|Сабақтан тыс|Außerhalb des Hörsaals|강의실 밖에서|教室の外へ|Além da sala de aula
与图书管理员交谈|Meet the librarian|Habla con el bibliotecario|Rencontrez le personnel de la bibliothèque|تعرّف إلى أمين المكتبة|Поговорите с библиотекарем|Кітапханашымен сөйлесіңіз|Sprich mit dem Bibliotheksteam|사서와 대화하기|司書と話す|Converse com o bibliotecário
前往 CCTE 前台|Visit CCTE reception|Visita la recepción de CCTE|Rendez-vous à l’accueil du CCTE|توجّه إلى استقبال CCTE|Подойдите к стойке CCTE|CCTE қабылдау бөліміне барыңыз|Besuche den Empfang im CCTE|CCTE 안내 데스크 방문|CCTE の受付に行く|Visite a recepção do CCTE
暂无记录|No entries yet.|Aún no hay entradas.|Aucune entrée pour le moment.|لا توجد سجلات بعد.|Записей пока нет.|Әзірге жазба жоқ.|Noch keine Einträge.|아직 기록이 없어요.|記録はまだありません。|Ainda não há registros.
添加本地计划|Add a local plan|Añadir plan en este dispositivo|Ajouter un projet sur cet appareil|إضافة خطة على الجهاز|Добавить план на устройстве|Құрылғыға жоспар қосу|Plan auf diesem Gerät speichern|이 기기에 일정 추가|この端末に予定を追加|Adicionar plano neste dispositivo
写下计划或私人笔记|Write a plan or a private note|Escribe un plan o una nota privada|Notez un projet ou une pensée personnelle|اكتب خطة أو ملاحظة خاصة|Запишите план или личную заметку|Жоспар немесе жеке жазба жазыңыз|Plan oder private Notiz eingeben|일정 또는 개인 메모 작성|予定や自分用のメモを書く|Escreva um plano ou uma nota pessoal
完成|Done|Listo|Terminé|تم|Готово|Дайын|Fertig|완료|完了|Concluído
开始探索|Enter campus|Entrar al campus|Entrer sur le campus|دخول الحرم|Войти в кампус|Кампусқа кіру|Campus betreten|캠퍼스 입장|キャンパスに入る|Entrar no campus
在地图上显示|Show on map|Ver en el mapa|Afficher sur le plan|عرض على الخريطة|Показать на карте|Картадан көрсету|Auf Karte zeigen|지도에 표시|地図に表示|Mostrar no mapa
离线资源包已验证|Offline pack verified|Paquete sin conexión verificado|Contenu hors ligne vérifié|تم التحقق من الحزمة دون اتصال|Офлайн-пакет проверен|Офлайн пакет тексерілді|Offlinepaket geprüft|오프라인 자료 확인 완료|オフラインデータを確認しました|Pacote offline verificado
Mark Library on the map|Marca la biblioteca en el mapa|Marquez la bibliothèque sur le plan|حدّد المكتبة على الخريطة|Отметьте библиотеку на карте|Кітапхананы картада белгілеңіз|Markiere die Bibliothek auf der Karte|지도에 도서관 표시하기|地図に図書館をマークする|Marque a biblioteca no mapa
Walk into the library|Entra en la biblioteca|Entrez dans la bibliothèque|ادخل المكتبة|Войдите в библиотеку|Кітапханаға кіріңіз|Betritt die Bibliothek|도서관에 들어가기|図書館に入る|Entre na biblioteca
Meet the IT desk staff|Habla con el personal de soporte técnico|Parlez à l’équipe d’assistance informatique|تحدّث مع موظفي الدعم التقني|Поговорите с сотрудниками ИТ-поддержки|IT қолдау қызметкерлерімен сөйлесіңіз|Sprich mit dem IT-Support|IT 지원 데스크 직원과 대화하기|ITサポート窓口のスタッフと話す|Converse com a equipe de suporte de TI
Read the IT guide|Lee la guía de informática|Consultez le guide informatique|اقرأ دليل خدمات التقنية|Прочитайте руководство по ИТ|IT нұсқаулығын оқыңыз|Lies den IT-Leitfaden|IT 안내서 읽기|ITガイドを読む|Leia o guia de TI
Bookmark a library or study resource|Guarda un recurso de la biblioteca o de estudio|Ajoutez une ressource de la bibliothèque ou d’étude aux favoris|أضف أحد موارد المكتبة أو الدراسة إلى المفضلة|Добавьте библиотечный или учебный ресурс в закладки|Кітапхана не оқу ресурсын бетбелгіге қосыңыз|Speichere eine Bibliotheks- oder Lernressource als Lesezeichen|도서관 또는 학습 자료 북마크하기|図書館の資料か学習リソースをブックマークする|Adicione um recurso da biblioteca ou de estudo aos favoritos
Record the view at the tower|Registra la vista desde la torre|Immortalisez la vue depuis la tour|سجّل المشهد عند البرج|Запечатлейте вид у башни|Мұнара маңындағы көріністі түсіріңіз|Halte die Aussicht am Turm fest|탑에서 풍경 기록하기|塔のそばで景色を記録する|Registre a vista junto à torre
Sit in the library|Siéntate en la biblioteca|Asseyez-vous à la bibliothèque|اجلس في المكتبة|Присядьте в библиотеке|Кітапханада орынға отырыңыз|Setz dich in der Bibliothek hin|도서관에 앉기|図書館で席に座る|Sente-se na biblioteca
Visit the group study area|Visita la zona de estudio en grupo|Rendez-vous dans l’espace de travail en groupe|زر منطقة الدراسة الجماعية|Посетите зону групповых занятий|Топтық оқу аймағына барыңыз|Besuche den Gruppenlernbereich|그룹 학습 공간 방문하기|グループ学習スペースに行く|Visite a área de estudo em grupo
Read the booking guide|Lee la guía de reservas|Lisez le guide de réservation|اقرأ دليل الحجز|Прочитайте инструкцию по бронированию|Брондау нұсқаулығын оқыңыз|Lies die Anleitung zur Buchung|예약 안내 읽기|予約ガイドを読む|Leia o guia de reservas
Meet the project student|Habla con el estudiante del proyecto|Rencontrez l’étudiant du projet|تحدّث مع الطالب المشارك في المشروع|Поговорите со студентом проекта|Жобаға қатысушы студентпен сөйлесіңіз|Sprich mit dem Studierenden aus dem Projekt|프로젝트 참여 학생과 대화하기|プロジェクトに参加する学生と話す|Converse com o estudante do projeto
Make a plan at a study spot|Crea un plan en un lugar de estudio|Ajoutez un projet dans un espace d’étude|أضف خطة في مكان للدراسة|Создайте план в учебной зоне|Оқу орнында жоспар құрыңыз|Erstelle an einem Lernplatz einen Plan|학습 공간에서 일정 만들기|学習スペースで予定を立てる|Crie um plano em um local de estudo
Read three different club profiles|Lee la descripción de tres clubes distintos|Consultez les fiches de trois clubs différents|اقرأ نبذات عن ثلاثة أندية مختلفة|Прочитайте описания трёх разных клубов|Үш түрлі клубтың сипаттамасын оқыңыз|Lies die Profile von drei verschiedenen Clubs|서로 다른 동아리 소개 세 개 읽기|異なる3団体の紹介を読む|Leia os perfis de três clubes diferentes
Bookmark a club you met|Guarda un club que hayas conocido|Ajoutez un club rencontré à vos favoris|أضف نادياً تعرّفت إليه إلى المفضلة|Добавьте знакомый клуб в закладки|Танысқан клубты бетбелгіге қосыңыз|Speichere einen kennengelernten Club als Lesezeichen|만나 본 동아리 북마크하기|訪問したサークルをブックマークする|Adicione aos favoritos um clube que conheceu
Ask about CCTW services|Pregunta por los servicios de CCTW|Renseignez-vous sur les services du CCTW|استفسر عن خدمات CCTW|Узнайте об услугах CCTW|CCTW қызметтері туралы сұраңыз|Erkundige dich nach den Angeboten im CCTW|CCTW 서비스 문의하기|CCTWのサービスについて聞く|Pergunte sobre os serviços do CCTW
Read the dining or mail guide|Lee la guía del comedor o de correos|Consultez le guide de restauration ou du courrier|اقرأ دليل الطعام أو البريد|Прочитайте памятку о питании или почте|Тамақтану не пошта нұсқаулығын оқыңыз|Lies den Leitfaden zur Mensa oder zur Post|식당 또는 우편 안내 읽기|食堂または郵便の案内を読む|Leia o guia de alimentação ou de serviços postais
Record the lakeside view|Registra la vista junto al lago|Immortalisez la vue au bord du lac|سجّل منظر البحيرة من الضفة|Запечатлейте вид у озера|Көл жағасындағы көріністі түсіріңіз|Halte den Blick vom Seeufer fest|호숫가 풍경 기록하기|湖畔の景色を記録する|Registre a vista à beira do lago
Misty morning|Mañana de niebla|Matin brumeux|صباح ضبابي|Туманное утро|Тұманды таң|Nebliger Morgen|안개 낀 아침|霧の朝|Manhã de neblina
Lantern night|Noche de faroles|Nuit aux lanternes|ليلة الفوانيس|Ночь фонарей|Шамдар түні|Laternennacht|등불이 켜진 밤|灯りの夜|Noite das lanternas
Bright noon|Mediodía soleado|Midi ensoleillé|ظهيرة مشمسة|Ясный полдень|Шуақты тал түс|Sonniger Mittag|맑은 한낮|晴れた昼|Meio-dia ensolarado
Journey complete|Recorrido completado|Parcours terminé|اكتملت الجولة|Маршрут пройден|Серуен аяқталды|Rundgang abgeschlossen|탐방 완료|探索完了|Percurso concluído
Open missions|Ver misiones|Voir les missions|عرض المهام|Открыть задания|Тапсырмаларды ашу|Aufgaben öffnen|퀘스트 보기|クエストを開く|Ver missões
All journeys complete|Todos los recorridos completados|Tous les parcours sont terminés|اكتملت جميع الجولات|Все маршруты пройдены|Барлық бағыт аяқталды|Alle Rundgänge abgeschlossen|모든 탐방 완료|すべての探索が完了しました|Todos os percursos concluídos
Windward · One lap|A contraviento · Una vuelta|Face au vent · Un tour|عكس الريح · لفة واحدة|Навстречу ветру · Один круг|Желге қарсы · Бір айналым|Gegen den Wind · Eine Runde|맞바람 · 한 바퀴|風に向かって・一周|Contra o vento · Uma volta
Save|Guardar|Enregistrer|حفظ|Сохранить|Сақтау|Speichern|저장|保存|Salvar
Saved · Remove bookmark|Guardado · Quitar de favoritos|Enregistré · Retirer des favoris|محفوظ · إزالة من المفضلة|Сохранено · Удалить закладку|Сақталды · Бетбелгіден алып тастау|Gespeichert · Lesezeichen entfernen|저장됨 · 북마크 삭제|保存済み・ブックマークを削除|Salvo · Remover dos favoritos
Clear marker|Quitar marcador|Retirer le repère|إزالة العلامة|Убрать метку|Белгіні өшіру|Markierung entfernen|표시 지우기|マーカーを削除|Remover marcador
Record the view|Registrar la vista|Immortaliser la vue|تسجيل المشهد|Запечатлеть вид|Көріністі түсіру|Aussicht festhalten|풍경 기록하기|景色を記録する|Registrar a vista
Sit down|Sentarse|S’asseoir|جلوس|Сесть|Отыру|Hinsetzen|앉기|座る|Sentar
Pet the cat|Acariciar al gato|Caresser le chat|ملاطفة القطة|Погладить кота|Мысықты сипау|Katze streicheln|고양이 쓰다듬기|猫をなでる|Fazer carinho no gato
衣橱|Wardrobe|Vestuario|Garde-robe|خزانة الملابس|Гардероб|Киім бөлмесі|Garderobe|옷장|クローゼット|Guarda-roupa
校园明信片|Campus postcard|Postal del campus|Carte postale du campus|بطاقة بريدية من الحرم|Открытка из кампуса|Кампус ашықхаты|Campuspostkarte|캠퍼스 엽서|キャンパスの絵はがき|Cartão-postal do campus
经典校服|Classic uniform|Uniforme clásico|Uniforme classique|الزي الكلاسيكي|Классическая форма|Классикалық форма|Klassische Uniform|기본 교복|定番の制服|Uniforme clássico
使用插画背景|Use illustrated background|Usar fondo ilustrado|Utiliser un fond illustré|استخدام خلفية مرسومة|Выбрать рисованный фон|Салынған фонды қолдану|Gezeichneten Hintergrund verwenden|일러스트 배경 사용|イラスト背景を使う|Usar fundo ilustrado
一起漫游|Walk together|Pasear juntos|Se promener ensemble|التجول معاً|Совместная прогулка|Бірге серуендеу|Gemeinsam spazieren|함께 걷기|一緒に歩く|Passear juntos
已收集|Collected|Recogidas|Collectés|تم جمعها|Собрано|Жиналды|Gesammelt|수집 완료|収集済み|Coletados
足球场|Soccer field|Campo de fútbol|Terrain de football|ملعب كرة القدم|Футбольное поле|Футбол алаңы|Fußballplatz|축구장|サッカー場|Campo de futebol
个人最佳|Personal best|Mejor marca personal|Record personnel|أفضل وقت شخصي|Личный рекорд|Жеке рекорд|Persönliche Bestzeit|개인 최고 기록|自己ベスト|Recorde pessoal
南门星轨|South Gate Orbit|Órbita de la puerta sur|Orbite de la porte sud|مدار البوابة الجنوبية|Орбита южных ворот|Оңтүстік қақпа орбитасы|Umlaufbahn am Südtor|남문 궤도|南門の軌道|Órbita do portão sul
日历与论坛|Calendar & forum|Calendario y foro|Calendrier et forum|التقويم والمنتدى|Календарь и форум|Күнтізбе және форум|Kalender und Forum|캘린더 및 게시판|カレンダーと掲示板|Calendário e fórum
联系主办方|Ask the organizer|Consultar al organizador|Contacter l’organisateur|اسأل المنظّم|Спросить организатора|Ұйымдастырушыдан сұрау|Veranstalter fragen|주최자에게 문의|主催者に質問する|Falar com o organizador
暂停任务|Pause this route|Pausar misión|Suspendre la mission|إيقاف المهمة مؤقتاً|Приостановить задание|Тапсырманы кідірту|Aufgabe pausieren|퀘스트 일시 정지|クエストを一時停止|Pausar missão
继续任务|Resume journey|Reanudar misión|Reprendre la mission|متابعة المهمة|Продолжить задание|Тапсырманы жалғастыру|Aufgabe fortsetzen|퀘스트 재개|クエストを再開|Retomar missão
校园公告与实时更新|Notices and live updates|Avisos y novedades|Annonces et actualités|الإعلانات والتحديثات|Объявления и новости|Хабарландырулар мен жаңалықтар|Mitteilungen und Neuigkeiten|공지 및 새 소식|お知らせと最新情報|Avisos e novidades
查看最新活动|Live events available|Ver próximos eventos|Voir les événements|عرض الفعاليات|Посмотреть события|Іс-шараларды көру|Veranstaltungen ansehen|행사 보기|イベントを見る|Ver eventos
在线社区|Online community|Comunidad en línea|Communauté en ligne|المجتمع متصل|Сообщество онлайн|Онлайн қауымдастық|Online-Community|온라인 커뮤니티|オンラインコミュニティ|Comunidade online
正在同步活动、社团和同行信息|Events, club desks and co-presence are syncing|Sincronizando eventos, clubes y paseos|Synchronisation des événements, clubs et promenades|جارٍ تحديث الفعاليات والأندية والجولات|Синхронизация мероприятий, клубов и прогулок|Іс-шаралар, клубтар мен серуендер жаңартылуда|Veranstaltungen, Clubs und Spaziergänge werden synchronisiert|행사, 동아리 및 산책 정보를 동기화하는 중|イベント、サークル、散歩の情報を同期中|Sincronizando eventos, clubes e passeios
打开在线校园|Open live campus|Abrir campus en línea|Ouvrir le campus en ligne|فتح الحرم عبر الإنترنت|Открыть онлайн-кампус|Онлайн кампусты ашу|Onlinecampus öffnen|온라인 캠퍼스 열기|オンラインキャンパスを開く|Abrir campus online
校园在线|CAMPUS LIVE|CAMPUS EN LÍNEA|الحرم متصل|КАМПУС ОНЛАЙН|ОНЛАЙН КАМПУС|CAMPUS ONLINE|온라인 캠퍼스|オンラインキャンパス|CAMPUS ONLINE
自然步行|Natural walk|Paso normal|Marche normale|المشي العادي|Обычный шаг|Қалыпты жүріс|Normales Gehen|일반 걷기|通常歩行|Passo normal
快速移动|Fast travel|Desplazamiento rápido|Déplacement rapide|تنقل سريع|Быстрое перемещение|Жылдам қозғалу|Schnelle Fortbewegung|빠른 이동|高速移動|Deslocamento rápido
四季图集|Seasonal gallery|Galería de estaciones|Galerie des saisons|معرض الفصول|Времена года|Жыл мезгілдері|Jahreszeiten|사계절 사진첩|四季のアルバム|Galeria das estações
对比四季|Compare seasons|Comparar estaciones|Comparer les saisons|قارن الفصول|Сравнить сезоны|Мезгілдерді салыстыру|Jahreszeiten vergleichen|계절 비교|季節を比較|Comparar estações
自动|Automatic|Automático|Automatique|تلقائي|Автоматически|Автоматты|Automatisch|자동|自動|Automático
停止步行|Stop walk|Detener paseo|Arrêter la marche|توقف عن المشي|Остановиться|Тоқтау|Anhalten|걷기 중지|歩行を停止|Parar de andar
小地图|Mini map|Minimapa|Mini-carte|الخريطة المصغرة|Мини-карта|Шағын карта|Minikarte|미니맵|ミニマップ|Minimapa
收起小地图|Fold map|Ocultar minimapa|Masquer la mini-carte|إخفاء الخريطة المصغرة|Свернуть карту|Картаны жию|Minikarte ausblenden|미니맵 접기|ミニマップを隠す|Ocultar minimapa
打开校园地图|Open campus map|Abrir mapa del campus|Ouvrir le plan du campus|فتح خريطة الحرم|Открыть карту кампуса|Кампус картасын ашу|Campusplan öffnen|캠퍼스 지도 열기|キャンパスマップを開く|Abrir mapa do campus
已到达目的地|Arrived · explore freely|Has llegado a tu destino|Vous êtes arrivé à destination|وصلت إلى وجهتك|Вы на месте|Межелі жерге жеттіңіз|Ziel erreicht|목적지에 도착했어요|目的地に到着しました|Você chegou ao destino
前方有障碍，已停止步行|Path interrupted · stopped|Camino bloqueado. Te has detenido.|Passage bloqué. Marche interrompue.|توقّف المشي لوجود عائق|Путь перекрыт. Движение остановлено.|Жол жабық. Жүру тоқтатылды.|Weg blockiert. Angehalten.|앞이 막혀 멈췄어요|障害物があるため停止しました|Caminho bloqueado. Caminhada interrompida.
观景时按 A 查看全校，R 环绕，C 换季。点击建筑查看详情，双击可通行的地面开始辅助步行。|In a view, A shows campus, R orbits and C changes season. Tap a building for details or double-click walkable ground to start walking.|Pulsa A para ver el campus, R para girar y C para cambiar de estación. Toca un edificio para ver detalles o haz doble clic en un camino para ir hasta allí.|Appuyez sur A pour voir le campus, R pour tourner et C pour changer de saison. Touchez un bâtiment pour en savoir plus ou double-cliquez sur un chemin pour vous y rendre.|اضغط A لعرض الحرم وR للدوران وC لتغيير الفصل. اضغط على مبنى لعرض التفاصيل أو انقر مرتين على ممر للمشي إليه.|A показывает кампус, R вращает камеру, C меняет сезон. Нажмите на здание для просмотра сведений или дважды нажмите на дорожку, чтобы пойти туда.|A — кампус көрінісі, R — айналдыру, C — мезгілді өзгерту. Ақпарат алу үшін ғимаратты, жүру үшін жолды екі рет басыңыз.|A zeigt den Campus, R dreht die Ansicht und C wechselt die Jahreszeit. Tippe für Details auf ein Gebäude oder doppelklicke auf einen Weg, um dorthin zu gehen.|A로 캠퍼스 전체를 보고 R로 회전하며 C로 계절을 바꿉니다. 건물을 누르면 정보가 표시되고 길을 두 번 누르면 그곳까지 걸어갑니다.|Aでキャンパス全体を表示、Rで周回、Cで季節を変更します。建物をタップすると詳細が表示され、道をダブルクリックするとそこまで歩きます。|A mostra o campus, R gira a câmera e C muda a estação. Toque em um prédio para ver detalhes ou clique duas vezes em um caminho para ir até lá.`;
    for(const row of rows.split('\n')){
      const values=row.split('|');
      if(values.length===codes.length-1)values.unshift(undefined);
      if(values.length!==codes.length)throw Error('Invalid UI translation: '+values[0]);
      if(labels.has(values[1]))throw Error('Duplicate UI translation: '+values[1]);
      labels.set(values[1],values);
    }
  }
  // Offline Traditional Chinese equivalents for authored campus copy only.
  const simplified='与专业东丝丢两个临为举么乌乐习书争于云产仅从们众优会伞传体侧倾储儿兰关兴养内册写农冲决况净减几凭击则刚创删别刹剑剧办务动励区医华协单卖占卫厅历压厨参双发变叙叠叶号后吗听启员响哒喷团园围国图圆场坏块坛墙声处备复够头夹奖学宁宝实审宽对寻导将尝层届属师带帮并广库应开异张弯强归当录径态总恼惊惯愿懒戏战户执扰护报担拟拥择挂挥换据摄摆摇数断无旧时昵昼显晓暂术机权杆条来构柜栀栅标栋栏树样档桥检楼槛横橱欢残毕气汇汉沉没浅测浏涟润渐温湿滚满灯灵灿点烦热爱状独猫献环现电画疗盏盖盘着码砖础确碍礼离种积称竖笔筑筛签简篮类紧纠红约纳纸线练组细织终绍经绑结绕绘给络统继绩续维综绿编缘缝缩网罗罚职联肤胶脑脚舍艺节芦苇范荫获萝营蓝虑虚补装裤见观规视览觉触计订认讨让训议记讶许论设访诀证评识诉诊词译试话询该详语误说请读课调谈谊谱贝负贡责败账质贴资赏赖赛赞赠跃践车轨转轮软轴轻载较辅辑输辫边达迁过迈运还这进远连适选递遗邮邻采鉴针钟钢铁铅铜银链销锁错键镜长门闭问间闻阅阔队阳阴阶际陈随隐雾静页顶项顺须顾预领频颗题额风飞饭饮饰饱饼馆馈马驳驻验骑骚鸟鹭麦黄龙准台群钮信';
  const traditional='與專業東絲丟兩個臨為舉麼烏樂習書爭於雲產僅從們眾優會傘傳體側傾儲兒蘭關興養內冊寫農衝決況淨減幾憑擊則剛創刪別剎劍劇辦務動勵區醫華協單賣佔衛廳歷壓廚參雙發變敘疊葉號後嗎聽啟員響噠噴團園圍國圖圓場壞塊壇牆聲處備復夠頭夾獎學寧寶實審寬對尋導將嘗層屆屬師帶幫並廣庫應開異張彎強歸當錄徑態總惱驚慣願懶戲戰戶執擾護報擔擬擁擇掛揮換據攝擺搖數斷無舊時暱晝顯曉暫術機權桿條來構櫃梔柵標棟欄樹樣檔橋檢樓檻橫櫥歡殘畢氣匯漢沈沒淺測瀏漣潤漸溫濕滾滿燈靈燦點煩熱愛狀獨貓獻環現電畫療盞蓋盤著碼磚礎確礙禮離種積稱竪筆築篩簽簡籃類緊糾紅約納紙線練組細織終紹經綁結繞繪給絡統繼績續維綜綠編緣縫縮網羅罰職聯膚膠腦腳捨藝節蘆葦範蔭獲蘿營藍慮虛補裝褲見觀規視覽覺觸計訂認討讓訓議記訝許論設訪訣證評識訴診詞譯試話詢該詳語誤說請讀課調談誼譜貝負貢責敗賬質貼資賞賴賽贊贈躍踐車軌轉輪軟軸輕載較輔輯輸辮邊達遷過邁運還這進遠連適選遞遺郵鄰採鑒針鐘鋼鐵鉛銅銀鏈銷鎖錯鍵鏡長門閉問間聞閱闊隊陽陰階際陳隨隱霧靜頁頂項順須顧預領頻顆題額風飛飯飲飾飽餅館饋馬駁駐驗騎騷鳥鷺麥黃龍準台群鈕信';
  const glyphs=new Map([...simplified].map((c,i)=>[c,traditional[i]]));
  const terms={
    '其余':'其餘','剩余':'剩餘','漫游':'漫遊','夜游':'夜遊','游览':'遊覽','游戏':'遊戲','游玩':'遊玩','旅游':'旅遊','导游':'導遊',
    '宿舍':'宿舍','宿舍楼':'宿舍樓','社区中心':'社區中心','查找':'尋找','联系':'聯絡','使用说明':'使用說明',
    '时光与声音':'光線與聲音','通用设置':'一般設定','账号':'帳號','历史':'歷史','里程':'里程',
    '设置':'設定','偏好设置':'偏好設定','鼠标':'滑鼠','点击':'點選','单击':'按一下','双击':'按兩下',
    '屏幕':'螢幕','信息':'資訊','消息':'訊息','文件':'檔案','文件夹':'資料夾','保存':'儲存','收藏':'收藏',
    '搜索':'搜尋','默认':'預設','登录':'登入','退出登录':'登出','密码':'密碼','网络':'網路',
    '在线':'線上','用户':'使用者','游客':'訪客','设备':'裝置','软件':'軟體','视频':'影片','加载':'載入',
    '导入':'匯入','导出':'匯出','链接':'連結','数据':'資料','头像':'頭像','反馈':'回饋','服务器':'伺服器',
    '浏览器':'瀏覽器','按钮':'按鈕','菜单':'選單','照片':'相片','社区':'社群','帖子':'貼文','发布':'發布',
    '这里':'這裡','那里':'那裡','哪里':'哪裡','日历':'日曆','复制':'複製','制作':'製作','计划':'計畫',
    '后台':'後台','头发':'頭髮','发夹':'髮夾','编发':'編髮','发带':'髮帶','长发':'長髮','台阶':'臺階',
    '回复':'回覆','返回':'返回','启用':'啟用','打印':'列印','打印机':'印表機','公交车':'公車'
  };
  const termPattern=new RegExp(Object.keys(terms).sort((a,b)=>b.length-a.length).join('|')+'|[一-鿿]','g');
  function hant(value){
    return typeof value==='string'?value.replace(termPattern,c=>terms[c]??glyphs.get(c)??c):value;
  }
  const translate=(value,lang)=>lang==='zh-Hant'?hant(labels.get(value)?.[0]??value):labels.get(value)?.[codes.indexOf(lang)]??value;
  const key=id=>id?'wj.lang.user.'+id:'wj.lang';
  const locale=l=>l==='zh'?'zh-CN':l;
  function preference(storage,system){
    const read=id=>{
      try{
        const v=storage?.getItem(key(id));
        // A linked bilingual page may display English without replacing the stored preference.
        if(!multilingual&&v==='zh-Hant')return 'zh';
        if(!multilingual&&Object.hasOwn(extraLanguages,v))return 'en';
        return supported(v)?v:null;
      }catch{return null;}
    };
    const explicit=new Map(),prompted=new Set();
    let user=0,current=read(0)||suggest(system);
    function choose(l){
      if(!supported(l))throw Error('unsupported locale');
      explicit.set(user,l);current=l;
      try{storage?.setItem(key(user),l);}catch{}
      return current;
    }
    function identify(id,synced,initial=false){
      if(!Number.isSafeInteger(id)||id<0)throw Error('account id');
      const old=user;
      user=id;
      if(!id){current=explicit.get(0)||read(0)||suggest(system);return null;}
      if(old===id)return null;
      const remote=supported(synced)?synced:null;
      const desired=explicit.get(id)||remote||read(id)||suggest(system);
      if(initial&&!explicit.has(0)){current=desired;return null;}
      if((remote||read(id)||explicit.has(id))&&desired!==current&&!prompted.has(id)){
        prompted.add(id);
        return desired;
      }
      return null;
    }
    return {read,choose,identify,get lang(){return current;},get id(){return user;}};
  }
  // These collections have complete Chinese and English editions only.
  // Resolve the whole collection before matching any generic UI label.
  const bilingualCollections=new Set(['target','arrival','find','cast','stamp','guide','review']);
  // Presentation copy only. Leave canonical campus data and search aliases intact.
  const displayNames={
    'ui.title':['DKU Online','DKU Online'],
    'ui.copy.boot':['校园概览','Overview'],
    'ui.copy.lookouts':['校园十六景','Sixteen views'],
    'ui.copy.walks':['校园漫游','Campus walks'],
    'ui.action.studio':['照相馆','Photo studio'],
    'letters.title':['校园来信','Campus letters'],
    'portrait.court':['使用插画背景','Use illustrated background'],
    'portrait.legacy':['经典校服','Classic uniform'],
    'atelier.title':['衣橱','Wardrobe'],
    'atelier.card':['校园明信片','Campus postcard'],
    'atelier.note':['校园一刻','A moment on campus'],
    'pond.play':['一起漫游','Walk together']
  };
  const format=(words,lang,k,vars={})=>{
    const pair=(multilingual && Object.hasOwn(displayNames,k) && displayNames[k])||words[k];
    if(!pair)throw Error('missing copy '+k);
    const source=pair[chinese(lang)?0:1];
    const copy=lang==='zh-Hant'?hant(source):bilingualCollections.has(k.split('.',1)[0])?source:translate(source,lang);
    return copy.replace(/\{(\w+)\}/g,(_,n)=>{
      if(!Object.hasOwn(vars,n))throw Error('missing variable '+n);
      return String(vars[n]);
    });
  };
  function campusDate(value,lang){
    const date=new Date(value);
    if(!Number.isFinite(+date))return '';
    return new Intl.DateTimeFormat(locale(lang),{timeZone:'Asia/Shanghai',year:'numeric',month:'short',day:'numeric',hour:'2-digit',minute:'2-digit',hourCycle:'h23'}).format(date);
  }
  function target(query,targets,aliases){
    const id=new URLSearchParams(query).get('target');
    if(!id||!/^[-a-zA-Z0-9_:]{1,140}$/.test(id))return null;
    const actual=Object.hasOwn(aliases,id)?aliases[id]:id;
    return Object.hasOwn(targets,actual)?actual:null;
  }
  function intent(hash){
    return /^#(?:event|notices?|map|channel|profile)\/[-a-zA-Z0-9_:]{1,140}$/.test(hash)?hash:null;
  }
  function noticeText(words,lang,n,field){
    const f=n.fields, original=f.original_language;
    const other=['zh','en'].includes(original)&&original!==(chinese(lang)?'zh':'en')&&!!f.alternate_title&&!!f.alternate_body;
    const copy=(k,vars)=>format(words,lang,k,vars);
    if(n.state==='WITHDRAWN')return field==='title'?copy('notice.withdrawn'):'';
    if(field==='language')return copy(other?'notice.author':['zh','en'].includes(original)?'notice.'+original+'Original':'language.original');
    if(field==='title'&&n.category==='CHANGE'&&n.event_title)
      return copy(n.cancelled?'notice.cancelled.title':'notice.revised.title',{event:n.event_title});
    return f[(other?'alternate_':'')+field]||'';
  }
  const api={noticeText,preference,format,suggest,locale,campusDate,target,intent};
  if(typeof document==='undefined'){global.CampusLocale=api;return;}
  let storage;try{storage=localStorage;}catch{}
  const state=preference(storage,navigator.language);
  const words=global.CampusWords;
  const root=document.documentElement;
  // Synchronous panel rendering only. Navigation always uses the saved locale.
  let edition;
  function withEdition(lang,render){
    const previous=edition;
    edition=lang;
    try{return render();}finally{edition=previous;}
  }
  const t=(k,args)=>format(words,edition??state.lang,k,args);
  const contentLocale=()=>chinese(state.lang)?state.lang:'en';
  const inLanguage=(lang,k,args)=>format(words,lang,k,args);
  const script=value=>state.lang==='zh-Hant'?hant(value):value;
  const currentScript=document.currentScript;
  const mode=currentScript.dataset.mode;
  const publicPage=mode==='public'||(mode==='server'&&!!intent(location.hash));
  let done,composing=false,pending=null,started=false;
  const ready=new Promise(resolve=>done=resolve);
  const subscriptions=new Set();
  const setLocale=()=>{
    root.lang=locale(state.lang);
    if(multilingual)root.dir=state.lang==='ar'?'rtl':'ltr';
    root.dataset.language=state.lang;
    for(const fn of subscriptions)fn(state.lang);
    window.dispatchEvent(new CustomEvent('campus-language',{detail:state.lang}));
  };
  function choose(l){
    if(composing){pending=l;return;}
    state.choose(l);setLocale();
  }
  const word=wjKey=>({wjKey,toString:()=>t(wjKey)});
  function watch(node,apply,slot='content'){
    node.__wjBindings??=new Map();
    node.__wjBindings.set(slot,apply);
    node.setAttribute('data-wj-bound','');
    apply();
    return node;
  }
  function bind(node,k,attr,vars){
    const leaf=attr?null:document.createTextNode('');
    if(leaf)node.append(leaf);
    const apply=()=>{
      const value=t(k,vars);
      if(attr)node.setAttribute(attr,value);
      else leaf.data=value;
    };
    return watch(node,apply,attr||'text');
  }
  subscriptions.add(()=>{
    for(const node of document.querySelectorAll('[data-wj-bound]'))for(const apply of node.__wjBindings?.values()||[])apply();
  });
  function preferred(){
    if(!multilingual){
      try{
        const value=storage?.getItem(key(state.id));
        if(Object.hasOwn(pickerNames,value))return value;
      }catch{}
    }
    return state.lang;
  }
  const toggle=()=>picker(false);
  function identify(id,synced,initial=false){
    const old=state.id,desired=state.identify(id,synced,initial);
    if(old!==state.id)document.getElementById('wj-conflict')?.remove();
    if(desired){
      const n=document.createElement('aside');n.id='wj-conflict';n.setAttribute('role','status');
      n.append(bind(document.createElement('span'),'language.conflict'));
      for(const [k,l] of [['language.use',desired],['language.keep',state.lang]]){
        const b=bind(document.createElement('button'),k);
        b.type='button';b.onclick=()=>{if(state.id===id)choose(l);n.remove();};n.append(b);
      }
      document.body.append(n);
    }else if(old!==state.id)setLocale();
  }
  function install(){
    if(started)return;started=true;
    function launch(){
      root.removeAttribute('data-language-pending');
      setLocale();done(state.lang);
    }
    if(mode!=='native'&&!(mode==='home'&&document.querySelector('#copy .go'))){
      const switcher=document.createElement('button');
      switcher.type='button';switcher.className='wj-switch';
      switcher.onclick=toggle;
      subscriptions.add(()=>{switcher.textContent=pickerNames[preferred()]+' ▾';switcher.title=t('ui.action.language');});
      (document.querySelector('.wj-prefs')||document.body).append(switcher);
      for(const dlg of document.querySelectorAll('#post-editor,#auth,#gate-menu')){
        const alt=document.createElement('button');
        alt.type='button';alt.className='wj-switch';alt.onclick=toggle;
        subscriptions.add(()=>alt.textContent=pickerNames[preferred()]+' ▾');
        dlg.append(alt);
      }
    }
    if(state.read(0)||publicPage){launch();return;}
    picker(true,launch);
  }
  function picker(initial,launch){
    if(document.querySelector('dialog.wj-gate[open]'))return;
    const current=preferred();
    const gate=document.createElement('dialog');
    gate.className='wj-gate';
    gate.dir=current==='ar'?'rtl':'ltr';
    gate.lang=locale(current);
    const title=document.createElement('div');
    title.className='locale-heading';
    const brand=document.createElement('strong');
    brand.textContent='DKU Online';brand.lang='en';brand.dir='ltr';
    const heading=document.createElement('span');
    heading.id='locale-heading';
    heading.textContent=({zh:'选择语言','zh-Hant':'選擇語言',en:'Choose a language',es:'Elige un idioma',fr:'Choisir une langue',
      ar:'اختر اللغة',ru:'Выберите язык',kk:'Тілді таңдаңыз',de:'Sprache wählen',ko:'언어 선택',
      ja:'言語を選択',pt:'Escolha um idioma'})[current];
    title.append(brand,heading);
    gate.setAttribute('aria-labelledby',heading.id);
    const list=document.createElement('div');list.className='locale-list';
    list.setAttribute('role','group');list.setAttribute('aria-labelledby',heading.id);
    const choices=pickerOrder.map(code=>{
      const name=pickerNames[code];
      const b=document.createElement('button');
      b.type='button';b.lang=locale(code);b.dir='auto';b.dataset.lang=code;
      b.textContent=name;b.setAttribute('aria-pressed',String(code===current));
      b.onclick=()=>{
        gate.close();gate.remove();
        if(supported(code))choose(code);
        else{
          // Linked pages have an English edition until their own translation is complete.
          state.choose(chinese(code)?'zh':'en');
          try{storage?.setItem(key(state.id),code);}catch{}
          setLocale();
        }
        if(initial)launch();
      };
      list.append(b);return b;
    });
    gate.append(title,list);
    const selected=choices.find(b=>b.dataset.lang===current);
    gate.onkeydown=e=>{
      if(e.isComposing||composing)return;
      const i=choices.indexOf(e.target);
      if(i<0)return;
      const next={ArrowUp:i-1,ArrowLeft:i-1,ArrowDown:i+1,ArrowRight:i+1,Home:0,End:choices.length-1}[e.key];
      if(typeof next!=='number')return;
      e.preventDefault();choices[(next+choices.length)%choices.length].focus();
    };
    if(initial)gate.oncancel=e=>e.preventDefault();
    else{
      gate.onclose=()=>gate.remove();
      const close=document.createElement('button');close.className='locale-close';close.type='button';
      close.textContent='×';close.setAttribute('aria-label',t('ui.copy.back'));
      close.onclick=()=>gate.close();gate.append(close);
    }
    document.body.prepend(gate);
    gate.showModal();selected.focus();
  }
  document.addEventListener('compositionstart',()=>composing=true,true);
  document.addEventListener('compositionend',()=>{composing=false;if(pending){const l=pending;pending=null;setTimeout(()=>choose(l),0);}},true);
  document.addEventListener('keydown',e=>{
    if((e.isComposing||composing||e.keyCode===229)&&e.key==='Enter')e.stopImmediatePropagation();
  },true);
  global.CampusLocale=Object.assign(api,{state,t,withEdition,inLanguage,contentLocale,script,text:value=>translate(value,edition??state.lang),name:()=>names[state.lang],word,watch,bind,notice:(n,field)=>noticeText(words,state.lang,n,field),choose,toggle,ready,identify,
    on(fn){subscriptions.add(fn);fn(state.lang);return ()=>subscriptions.delete(fn);},
    unread(count){return t('notice.unread.'+(count===0?'zero':count===1?'one':'other'),{count:new Intl.NumberFormat(locale(state.lang)).format(count)});},
    date(value){return t('clock.campus',{time:campusDate(value,state.lang)});},
    countdown(value,now=Date.now()){const count=Math.ceil((Date.parse(value)-now)/60000);return count>0?t(count===1?'clock.one':'clock.other',{count}):t('clock.now');}
  });
  if(!publicPage&&!state.read(0))root.dataset.languagePending='';
  setLocale();
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',install,{once:true});else install();
})(globalThis);
