package dev.coha;

final class Words {
    static final String[] languages = {"English","Русский","Deutsch","Español","Français","Português","Italiano","Polski","简体中文","日本語"};
    static final String[][] dictionary = {
        "Find a model|Swords|Maces|Golden apples|Language|Buy us a coffee!|Donate via Telegram|Donate online|Uploaded by|Reset|All categories|This category|Support OpenModels|Your donation helps keep the model library online.|Later|Main menu|Pause menu|Shortcut|Open gallery|Offline|Local only|No models|Enabled|Disabled|Name on site".split("[|]"),
        "Найти модельку|Мечи|Булавы|Золотые яблоки|Язык|Купи нам кофе!|Пожертвовать в Telegram|Пожертвовать на сайте|Загрузил|Сбросить|Все категории|Текущая категория|Поддержите OpenModels|Пожертвования помогают оплачивать сервер моделей.|Позже|Главное меню|Меню паузы|Клавиша|Открыть модели|Нет связи|Только локально|Нет моделей|Включено|Выключено|Ник на сайте".split("[|]"),
        "Modell suchen|Schwerter|Streitkolben|Goldäpfel|Sprache|Kaffee spenden!|Per Telegram|Auf der Website|Von|Zurücksetzen|Alle Kategorien|Diese Kategorie|OpenModels unterstützen|Spenden finanzieren den Modellserver.|Später|Hauptmenü|Pausenmenü|Taste|Modelle öffnen|Offline|Nur lokal|Keine Modelle|Ein|Aus|Name auf Website".split("[|]"),
        "Buscar modelo|Espadas|Mazas|Manzanas de oro|Idioma|¡Invítanos a café!|Donar en Telegram|Donar en la web|Autor|Restablecer|Todas|Categoría actual|Apoya OpenModels|Tu ayuda mantiene el servidor activo.|Luego|Menú principal|Pausa|Tecla|Abrir modelos|Sin conexión|Solo local|Sin modelos|Activado|Desactivado|Nick en web".split("[|]"),
        "Chercher un modèle|Épées|Masses|Pommes dorées|Langue|Offrez un café !|Via Telegram|Sur le site|Par|Réinitialiser|Tout|Cette catégorie|Soutenir OpenModels|Vos dons financent le serveur de modèles.|Plus tard|Menu principal|Pause|Touche|Ouvrir les modèles|Hors ligne|Local uniquement|Aucun modèle|Activé|Désactivé|Pseudo sur le site".split("[|]"),
        "Buscar modelo|Espadas|Maças|Maçãs douradas|Idioma|Um café para nós!|Doar no Telegram|Doar no site|Por|Redefinir|Tudo|Categoria atual|Apoie OpenModels|Sua doação mantém o servidor online.|Depois|Menu principal|Pausa|Tecla|Abrir modelos|Sem conexão|Só local|Sem modelos|Ativado|Desativado|Nome no site".split("[|]"),
        "Cerca modello|Spade|Mazze|Mele d’oro|Lingua|Offrici un caffè!|Dona su Telegram|Dona sul sito|Da|Ripristina|Tutto|Categoria attuale|Sostieni OpenModels|Le donazioni finanziano il server.|Dopo|Menu principale|Pausa|Tasto|Apri modelli|Offline|Solo locale|Nessun modello|Attivo|Disattivo|Nome sul sito".split("[|]"),
        "Szukaj modelu|Miecze|Buławy|Złote jabłka|Język|Postaw nam kawę!|Przez Telegram|Na stronie|Autor|Resetuj|Wszystkie|Ta kategoria|Wesprzyj OpenModels|Wpłaty pomagają opłacić serwer.|Później|Menu główne|Pauza|Klawisz|Otwórz modele|Brak sieci|Tylko lokalnie|Brak modeli|Wł.|Wył.|Nick na stronie".split("[|]"),
        "搜索模型|剑|重锤|金苹果|语言|请我们喝咖啡！|通过 Telegram 捐赠|网站捐赠|上传者|重置|所有分类|当前分类|支持 OpenModels|您的捐赠有助于支付服务器费用。|稍后|主菜单|暂停菜单|快捷键|打开模型库|离线|仅本地|暂无模型|开启|关闭|网站显示昵称".split("[|]"),
        "モデルを検索|剣|メイス|金のリンゴ|言語|コーヒーをおごる|Telegramで寄付|サイトで寄付|投稿者|リセット|全カテゴリ|このカテゴリ|OpenModelsを応援|寄付はサーバー費用に使われます。|後で|メインメニュー|ポーズ画面|キー|モデルを開く|オフライン|ローカルのみ|モデルなし|オン|オフ|サイトに名前表示".split("[|]")
    };
    static String t(int i) { return dictionary[OpenModels.config.language][i]; }
}


