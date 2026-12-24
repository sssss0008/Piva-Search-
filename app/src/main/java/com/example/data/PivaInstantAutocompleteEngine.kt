package com.example.data

import com.example.data.local.LocalBookmarkEntity
import com.example.data.remote.PivaLiveInstantWidgetsEngine
import java.util.Locale

enum class RichAutocompleteKind {
    INSTANT_ANSWER,
    DIRECT_SITE,
    VERTICAL_TOPIC,
    HISTORY_QUERY,
    WEB_SUGGESTION
}

data class RichAutocompleteItem(
    val id: String,
    val kind: RichAutocompleteKind,
    val primaryText: String,
    val secondaryText: String,
    val badgeLabel: String? = null,
    val directUrl: String? = null,
    val domain: String? = null,
    val verticalId: PivaVerticalId? = null,
    val queryToRun: String? = null
)

enum class QuickPinCategory(
    val id: String,
    val label: String,
    val subtitle: String
) {
    MY_PINS("my_pins", "Popular", "Google, Bing, Yahoo & top sites"),
    SEARCH_ENGINES("search_engines", "Search Engines", "Google, Bing, Yahoo, DuckDuckGo & more"),
    SOCIAL_MEDIA("social", "Social Media", "Facebook, YouTube, X, Instagram & more"),
    INFORMATION("information", "Information", "Wikipedia, Britannica & reference"),
    NEWS_WORLD("news", "News", "Global & breaking journalism"),
    FINANCE("finance", "Finance", "Markets, investing & personal finance"),
    HEALTH("health", "Health", "Medical references & clinics"),
    AI_TOOLS("ai_tools", "AI Tools", "ChatGPT, Claude, Piva AI & models"),
    CODING_AI("coding", "Coding", "Repos, docs, Q&A & tutorials"),
    EDUCATION("education", "Education", "Courses, research & study tools"),
    SHOPPING("shopping", "Shopping", "Global & regional stores"),
    SPORTS("sports", "Sports", "Live scores, cricket, football & more"),
    ENTERTAINMENT("entertainment", "Entertainment", "Streaming, music, movies & gaming"),
    TRAVEL_MAPS("travel", "Travel & Maps", "Maps, flights, stays & guides")
}

data class QuickPinSite(
    val id: String,
    val title: String,
    val domain: String,
    val url: String,
    val category: String,
    val isUserBookmark: Boolean = false
)

/**
 * Zero-latency (< 2ms) As-You-Type Rich Autocomplete & Arc-Style Categorized Quick Pins Engine.
 * Evaluates inline math/unit/widget previews, matches 40+ trusted website shortcuts (including
 * LinkedIn, Mayo Clinic, Amazon, Daraz, GitHub, W3Schools, BBC, ESPN), matches all 50 vertical
 * traffic directories & 230-category Master Directory, and powers categorized Pinned Sites with logos.
 */
object PivaInstantAutocompleteEngine {

    private data class KnownSiteShortcut(
        val name: String,
        val domain: String,
        val url: String,
        val category: String,
        val aliases: List<String> = emptyList()
    )

    private val knownSites: List<KnownSiteShortcut> = listOf(
        KnownSiteShortcut("Google", "google.com", "https://www.google.com/", "Search Engine", listOf("goog", "g")),
        KnownSiteShortcut("Bing", "bing.com", "https://www.bing.com/", "Search Engine", listOf("microsoft bing")),
        KnownSiteShortcut("Yahoo", "yahoo.com", "https://www.yahoo.com/", "Search Engine", listOf("yahoo search")),
        KnownSiteShortcut("DuckDuckGo", "duckduckgo.com", "https://duckduckgo.com/", "Search Engine", listOf("ddg")),
        KnownSiteShortcut("Brave Search", "search.brave.com", "https://search.brave.com/", "Search Engine", listOf("brave")),
        KnownSiteShortcut("Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/", "Encyclopedia", listOf("wiki")),
        KnownSiteShortcut("Britannica", "britannica.com", "https://www.britannica.com/", "Encyclopedia", listOf("encyclopedia", "brit")),
        KnownSiteShortcut("Facebook", "facebook.com", "https://www.facebook.com/", "Social Media", listOf("fb")),
        KnownSiteShortcut("Instagram", "instagram.com", "https://www.instagram.com/", "Social Media", listOf("ig", "insta")),
        KnownSiteShortcut("X (Twitter)", "x.com", "https://x.com/", "Social Media", listOf("twitter", "x")),
        KnownSiteShortcut("Mayo Clinic", "mayoclinic.org", "https://www.mayoclinic.org/", "Health", listOf("mayo")),
        KnownSiteShortcut("Johns Hopkins", "hopkinsmedicine.org", "https://www.hopkinsmedicine.org/health", "Health", listOf("hopkins")),
        KnownSiteShortcut("WebMD", "webmd.com", "https://www.webmd.com/", "Health"),
        KnownSiteShortcut("PubMed (NIH)", "pubmed.ncbi.nlm.nih.gov", "https://pubmed.ncbi.nlm.nih.gov/", "Health & Research", listOf("nih", "pubmed")),
        KnownSiteShortcut("LinkedIn", "linkedin.com", "https://www.linkedin.com/pulse/", "Professional & Jobs", listOf("li", "linkedin")),
        KnownSiteShortcut("GitHub", "github.com", "https://github.com/", "Coding", listOf("gh")),
        KnownSiteShortcut("Stack Overflow", "stackoverflow.com", "https://stackoverflow.com/", "Coding", listOf("so", "stack")),
        KnownSiteShortcut("W3Schools", "w3schools.com", "https://www.w3schools.com/", "Coding", listOf("w3")),
        KnownSiteShortcut("GeeksforGeeks", "geeksforgeeks.org", "https://www.geeksforgeeks.org/", "Coding", listOf("gfg")),
        KnownSiteShortcut("freeCodeCamp", "freecodecamp.org", "https://www.freecodecamp.org/news/", "Coding", listOf("fcc")),
        KnownSiteShortcut("MDN Web Docs", "developer.mozilla.org", "https://developer.mozilla.org/", "Coding", listOf("mdn")),
        KnownSiteShortcut("TutorialsPoint", "tutorialspoint.com", "https://www.tutorialspoint.com/", "Coding"),
        KnownSiteShortcut("Amazon", "amazon.com", "https://www.amazon.com/", "Shopping", listOf("amzn")),
        KnownSiteShortcut("Daraz", "daraz.com.np", "https://www.daraz.com.np/", "Shopping"),
        KnownSiteShortcut("Flipkart", "flipkart.com", "https://www.flipkart.com/", "Shopping"),
        KnownSiteShortcut("eBay", "ebay.com", "https://www.ebay.com/", "Shopping"),
        KnownSiteShortcut("Shopify", "shopify.com", "https://www.shopify.com/", "Shopping"),
        KnownSiteShortcut("Nykaa", "nykaa.com", "https://www.nykaa.com/", "Shopping"),
        KnownSiteShortcut("Myntra", "myntra.com", "https://www.myntra.com/", "Shopping"),
        KnownSiteShortcut("BBC News", "bbc.com", "https://www.bbc.com/news", "News", listOf("bbc")),
        KnownSiteShortcut("Reuters", "reuters.com", "https://www.reuters.com/", "News"),
        KnownSiteShortcut("CNN", "cnn.com", "https://edition.cnn.com/", "News"),
        KnownSiteShortcut("CNBC", "cnbc.com", "https://www.cnbc.com/", "Finance & News"),
        KnownSiteShortcut("TradingView", "tradingview.com", "https://www.tradingview.com/markets/", "Finance"),
        KnownSiteShortcut("Moneycontrol", "moneycontrol.com", "https://www.moneycontrol.com/", "Finance"),
        KnownSiteShortcut("Investopedia", "investopedia.com", "https://www.investopedia.com/", "Finance"),
        KnownSiteShortcut("Mint", "livemint.com", "https://www.livemint.com/", "Finance"),
        KnownSiteShortcut("ESPN", "espn.com", "https://www.espn.com/", "Sports"),
        KnownSiteShortcut("ESPNcricinfo", "espncricinfo.com", "https://www.espncricinfo.com/", "Cricket", listOf("cricinfo")),
        KnownSiteShortcut("YouTube", "youtube.com", "https://www.youtube.com/", "Video", listOf("yt")),
        KnownSiteShortcut("Reddit", "reddit.com", "https://www.reddit.com/", "Social"),
        KnownSiteShortcut("Hacker News", "news.ycombinator.com", "https://news.ycombinator.com/", "Tech News", listOf("hn")),
        KnownSiteShortcut("arXiv", "arxiv.org", "https://arxiv.org/", "Research"),
        KnownSiteShortcut("Khan Academy", "khanacademy.org", "https://www.khanacademy.org/", "Education", listOf("khan")),
        KnownSiteShortcut("Coursera", "coursera.org", "https://www.coursera.org/", "Education"),
        KnownSiteShortcut("MIT OpenCourseWare", "ocw.mit.edu", "https://ocw.mit.edu/", "Education", listOf("mit")),
        KnownSiteShortcut("OpenStreetMap", "openstreetmap.org", "https://www.openstreetmap.org/", "Maps", listOf("osm")),
        KnownSiteShortcut("Hugging Face", "huggingface.co", "https://huggingface.co/", "AI & ML", listOf("hf"))
    )

    private val defaultHomePins: List<QuickPinSite> = listOf(
        QuickPinSite("pin_google", "Google", "google.com", "https://www.google.com/", "Search Engines"),
        QuickPinSite("pin_bing", "Bing", "bing.com", "https://www.bing.com/", "Search Engines"),
        QuickPinSite("pin_yahoo", "Yahoo", "yahoo.com", "https://www.yahoo.com/", "Search Engines"),
        QuickPinSite("pin_wiki", "Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/", "Information"),
        QuickPinSite("pin_yt", "YouTube", "youtube.com", "https://www.youtube.com/", "Social Media"),
        QuickPinSite("pin_mayo", "Mayo Clinic", "mayoclinic.org", "https://www.mayoclinic.org/", "Health"),
        QuickPinSite("pin_linkedin", "LinkedIn", "linkedin.com", "https://www.linkedin.com/", "Social Media"),
        QuickPinSite("pin_britannica", "Britannica", "britannica.com", "https://www.britannica.com/", "Information"),
        QuickPinSite("pin_ddg", "DuckDuckGo", "duckduckgo.com", "https://duckduckgo.com/", "Search Engines"),
        QuickPinSite("pin_brave", "Brave", "search.brave.com", "https://search.brave.com/", "Search Engines"),
        QuickPinSite("pin_investopedia", "Investopedia", "investopedia.com", "https://www.investopedia.com/", "Finance"),
        QuickPinSite("pin_bbc", "BBC News", "bbc.com", "https://www.bbc.com/news", "News")
    )

    private val categorizedPins: Map<QuickPinCategory, List<QuickPinSite>> = mapOf(
        QuickPinCategory.SEARCH_ENGINES to listOf(
            QuickPinSite("se_google", "Google", "google.com", "https://www.google.com/", "Search Engines"),
            QuickPinSite("se_bing", "Bing", "bing.com", "https://www.bing.com/", "Search Engines"),
            QuickPinSite("se_yahoo", "Yahoo", "yahoo.com", "https://www.yahoo.com/", "Search Engines"),
            QuickPinSite("se_ddg", "DuckDuckGo", "duckduckgo.com", "https://duckduckgo.com/", "Search Engines"),
            QuickPinSite("se_brave", "Brave Search", "search.brave.com", "https://search.brave.com/", "Search Engines"),
            QuickPinSite("se_ecosia", "Ecosia", "ecosia.org", "https://www.ecosia.org/", "Search Engines"),
            QuickPinSite("se_startpage", "Startpage", "startpage.com", "https://www.startpage.com/", "Search Engines"),
            QuickPinSite("se_qwant", "Qwant", "qwant.com", "https://www.qwant.com/", "Search Engines"),
            QuickPinSite("se_yandex", "Yandex", "yandex.com", "https://yandex.com/", "Search Engines"),
            QuickPinSite("se_wolfram", "WolframAlpha", "wolframalpha.com", "https://www.wolframalpha.com/", "Search Engines"),
            QuickPinSite("se_wikipedia", "Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/", "Search Engines"),
            QuickPinSite("se_scholar", "Scholar", "scholar.google.com", "https://scholar.google.com/", "Search Engines")
        ),
        QuickPinCategory.SOCIAL_MEDIA to listOf(
            QuickPinSite("soc_facebook", "Facebook", "facebook.com", "https://www.facebook.com/", "Social Media"),
            QuickPinSite("soc_youtube", "YouTube", "youtube.com", "https://www.youtube.com/", "Social Media"),
            QuickPinSite("soc_x", "X", "x.com", "https://x.com/", "Social Media"),
            QuickPinSite("soc_instagram", "Instagram", "instagram.com", "https://www.instagram.com/", "Social Media"),
            QuickPinSite("soc_reddit", "Reddit", "reddit.com", "https://www.reddit.com/", "Social Media"),
            QuickPinSite("soc_linkedin", "LinkedIn", "linkedin.com", "https://www.linkedin.com/", "Social Media"),
            QuickPinSite("soc_tiktok", "TikTok", "tiktok.com", "https://www.tiktok.com/", "Social Media"),
            QuickPinSite("soc_discord", "Discord", "discord.com", "https://discord.com/", "Social Media"),
            QuickPinSite("soc_pinterest", "Pinterest", "pinterest.com", "https://www.pinterest.com/", "Social Media"),
            QuickPinSite("soc_whatsapp", "WhatsApp", "whatsapp.com", "https://web.whatsapp.com/", "Social Media"),
            QuickPinSite("soc_telegram", "Telegram", "telegram.org", "https://web.telegram.org/", "Social Media"),
            QuickPinSite("soc_snapchat", "Snapchat", "snapchat.com", "https://www.snapchat.com/", "Social Media")
        ),
        QuickPinCategory.INFORMATION to listOf(
            QuickPinSite("info_wikipedia", "Wikipedia", "en.wikipedia.org", "https://en.wikipedia.org/", "Information"),
            QuickPinSite("info_britannica", "Britannica", "britannica.com", "https://www.britannica.com/", "Information"),
            QuickPinSite("info_wolfram", "WolframAlpha", "wolframalpha.com", "https://www.wolframalpha.com/", "Information"),
            QuickPinSite("info_archive", "Internet Archive", "archive.org", "https://archive.org/", "Information"),
            QuickPinSite("info_scholar", "Google Scholar", "scholar.google.com", "https://scholar.google.com/", "Information"),
            QuickPinSite("info_factbook", "World Factbook", "cia.gov", "https://www.cia.gov/the-world-factbook/", "Information"),
            QuickPinSite("info_stanford", "Stanford Encyc.", "plato.stanford.edu", "https://plato.stanford.edu/", "Information"),
            QuickPinSite("info_dictionary", "Dictionary.com", "dictionary.com", "https://www.dictionary.com/", "Information"),
            QuickPinSite("info_merriam", "Merriam-Webster", "merriam-webster.com", "https://www.merriam-webster.com/", "Information"),
            QuickPinSite("info_owid", "Our World Data", "ourworldindata.org", "https://ourworldindata.org/", "Information"),
            QuickPinSite("info_smithsonian", "Smithsonian", "si.edu", "https://www.si.edu/", "Information"),
            QuickPinSite("info_worldhistory", "World History", "worldhistory.org", "https://www.worldhistory.org/", "Information")
        ),
        QuickPinCategory.NEWS_WORLD to listOf(
            QuickPinSite("news_bbc", "BBC News", "bbc.com", "https://www.bbc.com/news", "News"),
            QuickPinSite("news_reuters", "Reuters", "reuters.com", "https://www.reuters.com/", "News"),
            QuickPinSite("news_ap", "AP News", "apnews.com", "https://apnews.com/", "News"),
            QuickPinSite("news_guardian", "The Guardian", "theguardian.com", "https://www.theguardian.com/", "News"),
            QuickPinSite("news_aljazeera", "Al Jazeera", "aljazeera.com", "https://www.aljazeera.com/", "News"),
            QuickPinSite("news_cnn", "CNN", "cnn.com", "https://edition.cnn.com/", "News"),
            QuickPinSite("news_npr", "NPR", "npr.org", "https://www.npr.org/", "News"),
            QuickPinSite("news_bloomberg", "Bloomberg", "bloomberg.com", "https://www.bloomberg.com/", "News"),
            QuickPinSite("news_nytimes", "NY Times", "nytimes.com", "https://www.nytimes.com/", "News"),
            QuickPinSite("news_economist", "The Economist", "economist.com", "https://www.economist.com/", "News"),
            QuickPinSite("news_sky", "Sky News", "news.sky.com", "https://news.sky.com/", "News"),
            QuickPinSite("news_cnbc", "CNBC", "cnbc.com", "https://www.cnbc.com/", "News")
        ),
        QuickPinCategory.FINANCE to listOf(
            QuickPinSite("fin_investopedia", "Investopedia", "investopedia.com", "https://www.investopedia.com/", "Finance"),
            QuickPinSite("fin_yahoo", "Yahoo Finance", "finance.yahoo.com", "https://finance.yahoo.com/", "Finance"),
            QuickPinSite("fin_tradingview", "TradingView", "tradingview.com", "https://www.tradingview.com/markets/", "Finance"),
            QuickPinSite("fin_bloomberg", "Bloomberg", "bloomberg.com", "https://www.bloomberg.com/markets", "Finance"),
            QuickPinSite("fin_reuters", "Reuters Finance", "reuters.com", "https://www.reuters.com/markets/", "Finance"),
            QuickPinSite("fin_cnbc", "CNBC", "cnbc.com", "https://www.cnbc.com/", "Finance"),
            QuickPinSite("fin_marketwatch", "MarketWatch", "marketwatch.com", "https://www.marketwatch.com/", "Finance"),
            QuickPinSite("fin_nerdwallet", "NerdWallet", "nerdwallet.com", "https://www.nerdwallet.com/", "Finance"),
            QuickPinSite("fin_bankrate", "Bankrate", "bankrate.com", "https://www.bankrate.com/", "Finance"),
            QuickPinSite("fin_morningstar", "Morningstar", "morningstar.com", "https://www.morningstar.com/", "Finance"),
            QuickPinSite("fin_cmc", "CoinMarketCap", "coinmarketcap.com", "https://coinmarketcap.com/", "Finance"),
            QuickPinSite("fin_moneycontrol", "Moneycontrol", "moneycontrol.com", "https://www.moneycontrol.com/", "Finance")
        ),
        QuickPinCategory.HEALTH to listOf(
            QuickPinSite("hlth_mayo", "Mayo Clinic", "mayoclinic.org", "https://www.mayoclinic.org/", "Health"),
            QuickPinSite("hlth_hopkins", "Johns Hopkins", "hopkinsmedicine.org", "https://www.hopkinsmedicine.org/health", "Health"),
            QuickPinSite("hlth_cleveland", "Cleveland Clinic", "my.clevelandclinic.org", "https://my.clevelandclinic.org/", "Health"),
            QuickPinSite("hlth_who", "WHO", "who.int", "https://www.who.int/", "Health"),
            QuickPinSite("hlth_cdc", "CDC", "cdc.gov", "https://www.cdc.gov/", "Health"),
            QuickPinSite("hlth_pubmed", "PubMed NIH", "pubmed.ncbi.nlm.nih.gov", "https://pubmed.ncbi.nlm.nih.gov/", "Health"),
            QuickPinSite("hlth_medline", "MedlinePlus", "medlineplus.gov", "https://medlineplus.gov/", "Health"),
            QuickPinSite("hlth_webmd", "WebMD", "webmd.com", "https://www.webmd.com/", "Health"),
            QuickPinSite("hlth_healthline", "Healthline", "healthline.com", "https://www.healthline.com/", "Health"),
            QuickPinSite("hlth_nhs", "NHS", "nhs.uk", "https://www.nhs.uk/", "Health"),
            QuickPinSite("hlth_harvard", "Harvard Health", "health.harvard.edu", "https://www.health.harvard.edu/", "Health"),
            QuickPinSite("hlth_drugs", "Drugs.com", "drugs.com", "https://www.drugs.com/", "Health")
        ),
        QuickPinCategory.AI_TOOLS to listOf(
            QuickPinSite("ai_chatgpt", "ChatGPT", "chatgpt.com", "https://chatgpt.com/", "AI Tools"),
            QuickPinSite("ai_claude", "Claude", "claude.ai", "https://claude.ai/", "AI Tools"),
            QuickPinSite("ai_gemini", "Gemini", "gemini.google.com", "https://gemini.google.com/", "AI Tools"),
            QuickPinSite("ai_perplexity", "Perplexity", "perplexity.ai", "https://www.perplexity.ai/", "AI Tools"),
            QuickPinSite("ai_huggingface", "Hugging Face", "huggingface.co", "https://huggingface.co/", "AI Tools"),
            QuickPinSite("ai_notebooklm", "NotebookLM", "notebooklm.google.com", "https://notebooklm.google.com/", "AI Tools"),
            QuickPinSite("ai_deepseek", "DeepSeek", "chat.deepseek.com", "https://chat.deepseek.com/", "AI Tools"),
            QuickPinSite("ai_mistral", "Mistral", "chat.mistral.ai", "https://chat.mistral.ai/", "AI Tools"),
            QuickPinSite("ai_poe", "Poe", "poe.com", "https://poe.com/", "AI Tools"),
            QuickPinSite("ai_kaggle", "Kaggle", "kaggle.com", "https://www.kaggle.com/", "AI Tools"),
            QuickPinSite("ai_midjourney", "Midjourney", "midjourney.com", "https://www.midjourney.com/", "AI Tools"),
            QuickPinSite("ai_cohere", "Cohere", "cohere.com", "https://cohere.com/", "AI Tools")
        ),
        QuickPinCategory.CODING_AI to listOf(
            QuickPinSite("code_github", "GitHub", "github.com", "https://github.com/", "Coding"),
            QuickPinSite("code_so", "Stack Overflow", "stackoverflow.com", "https://stackoverflow.com/", "Coding"),
            QuickPinSite("code_mdn", "MDN Web Docs", "developer.mozilla.org", "https://developer.mozilla.org/", "Coding"),
            QuickPinSite("code_w3", "W3Schools", "w3schools.com", "https://www.w3schools.com/", "Coding"),
            QuickPinSite("code_gfg", "GeeksforGeeks", "geeksforgeeks.org", "https://www.geeksforgeeks.org/", "Coding"),
            QuickPinSite("code_fcc", "freeCodeCamp", "freecodecamp.org", "https://www.freecodecamp.org/", "Coding"),
            QuickPinSite("code_gitlab", "GitLab", "gitlab.com", "https://gitlab.com/", "Coding"),
            QuickPinSite("code_leetcode", "LeetCode", "leetcode.com", "https://leetcode.com/", "Coding"),
            QuickPinSite("code_codepen", "CodePen", "codepen.io", "https://codepen.io/", "Coding"),
            QuickPinSite("code_devdocs", "DevDocs", "devdocs.io", "https://devdocs.io/", "Coding"),
            QuickPinSite("code_hn", "Hacker News", "news.ycombinator.com", "https://news.ycombinator.com/", "Coding"),
            QuickPinSite("code_kotlin", "Kotlin Docs", "kotlinlang.org", "https://kotlinlang.org/docs/home.html", "Coding")
        ),
        QuickPinCategory.EDUCATION to listOf(
            QuickPinSite("edu_khan", "Khan Academy", "khanacademy.org", "https://www.khanacademy.org/", "Education"),
            QuickPinSite("edu_coursera", "Coursera", "coursera.org", "https://www.coursera.org/", "Education"),
            QuickPinSite("edu_edx", "edX", "edx.org", "https://www.edx.org/", "Education"),
            QuickPinSite("edu_mit", "MIT OCW", "ocw.mit.edu", "https://ocw.mit.edu/", "Education"),
            QuickPinSite("edu_arxiv", "arXiv", "arxiv.org", "https://arxiv.org/", "Education"),
            QuickPinSite("edu_duolingo", "Duolingo", "duolingo.com", "https://www.duolingo.com/", "Education"),
            QuickPinSite("edu_brilliant", "Brilliant", "brilliant.org", "https://brilliant.org/", "Education"),
            QuickPinSite("edu_jstor", "JSTOR", "jstor.org", "https://www.jstor.org/", "Education"),
            QuickPinSite("edu_quizlet", "Quizlet", "quizlet.com", "https://quizlet.com/", "Education"),
            QuickPinSite("edu_ted", "TED", "ted.com", "https://www.ted.com/", "Education"),
            QuickPinSite("edu_openstax", "OpenStax", "openstax.org", "https://openstax.org/", "Education"),
            QuickPinSite("edu_udemy", "Udemy", "udemy.com", "https://www.udemy.com/", "Education")
        ),
        QuickPinCategory.SHOPPING to listOf(
            QuickPinSite("shop_amazon", "Amazon", "amazon.com", "https://www.amazon.com/", "Shopping"),
            QuickPinSite("shop_daraz", "Daraz", "daraz.com.np", "https://www.daraz.com.np/", "Shopping"),
            QuickPinSite("shop_flipkart", "Flipkart", "flipkart.com", "https://www.flipkart.com/", "Shopping"),
            QuickPinSite("shop_ebay", "eBay", "ebay.com", "https://www.ebay.com/", "Shopping"),
            QuickPinSite("shop_walmart", "Walmart", "walmart.com", "https://www.walmart.com/", "Shopping"),
            QuickPinSite("shop_etsy", "Etsy", "etsy.com", "https://www.etsy.com/", "Shopping"),
            QuickPinSite("shop_bestbuy", "Best Buy", "bestbuy.com", "https://www.bestbuy.com/", "Shopping"),
            QuickPinSite("shop_aliexpress", "AliExpress", "aliexpress.com", "https://www.aliexpress.com/", "Shopping"),
            QuickPinSite("shop_target", "Target", "target.com", "https://www.target.com/", "Shopping"),
            QuickPinSite("shop_ikea", "IKEA", "ikea.com", "https://www.ikea.com/", "Shopping"),
            QuickPinSite("shop_newegg", "Newegg", "newegg.com", "https://www.newegg.com/", "Shopping"),
            QuickPinSite("shop_costco", "Costco", "costco.com", "https://www.costco.com/", "Shopping")
        ),
        QuickPinCategory.SPORTS to listOf(
            QuickPinSite("spt_espn", "ESPN", "espn.com", "https://www.espn.com/", "Sports"),
            QuickPinSite("spt_cricinfo", "ESPNcricinfo", "espncricinfo.com", "https://www.espncricinfo.com/", "Sports"),
            QuickPinSite("spt_bbcsport", "BBC Sport", "bbc.com", "https://www.bbc.com/sport", "Sports"),
            QuickPinSite("spt_skysports", "Sky Sports", "skysports.com", "https://www.skysports.com/", "Sports"),
            QuickPinSite("spt_cricbuzz", "Cricbuzz", "cricbuzz.com", "https://www.cricbuzz.com/", "Sports"),
            QuickPinSite("spt_fifa", "FIFA", "fifa.com", "https://www.fifa.com/", "Sports"),
            QuickPinSite("spt_nba", "NBA", "nba.com", "https://www.nba.com/", "Sports"),
            QuickPinSite("spt_f1", "Formula 1", "formula1.com", "https://www.formula1.com/", "Sports"),
            QuickPinSite("spt_goal", "Goal", "goal.com", "https://www.goal.com/", "Sports"),
            QuickPinSite("spt_bleacher", "Bleacher Report", "bleacherreport.com", "https://bleacherreport.com/", "Sports"),
            QuickPinSite("spt_flashscore", "Flashscore", "flashscore.com", "https://www.flashscore.com/", "Sports"),
            QuickPinSite("spt_olympics", "Olympics", "olympics.com", "https://olympics.com/", "Sports")
        ),
        QuickPinCategory.ENTERTAINMENT to listOf(
            QuickPinSite("ent_netflix", "Netflix", "netflix.com", "https://www.netflix.com/", "Entertainment"),
            QuickPinSite("ent_spotify", "Spotify", "spotify.com", "https://open.spotify.com/", "Entertainment"),
            QuickPinSite("ent_twitch", "Twitch", "twitch.tv", "https://www.twitch.tv/", "Entertainment"),
            QuickPinSite("ent_imdb", "IMDb", "imdb.com", "https://www.imdb.com/", "Entertainment"),
            QuickPinSite("ent_letterboxd", "Letterboxd", "letterboxd.com", "https://letterboxd.com/", "Entertainment"),
            QuickPinSite("ent_soundcloud", "SoundCloud", "soundcloud.com", "https://soundcloud.com/", "Entertainment"),
            QuickPinSite("ent_rottentomatoes", "Rotten Tomatoes", "rottentomatoes.com", "https://www.rottentomatoes.com/", "Entertainment"),
            QuickPinSite("ent_goodreads", "Goodreads", "goodreads.com", "https://www.goodreads.com/", "Entertainment"),
            QuickPinSite("ent_steam", "Steam", "store.steampowered.com", "https://store.steampowered.com/", "Entertainment"),
            QuickPinSite("ent_ign", "IGN", "ign.com", "https://www.ign.com/", "Entertainment"),
            QuickPinSite("ent_primevideo", "Prime Video", "primevideo.com", "https://www.primevideo.com/", "Entertainment"),
            QuickPinSite("ent_disney", "Disney+", "disneyplus.com", "https://www.disneyplus.com/", "Entertainment")
        ),
        QuickPinCategory.TRAVEL_MAPS to listOf(
            QuickPinSite("trv_osm", "OpenStreetMap", "openstreetmap.org", "https://www.openstreetmap.org/", "Travel & Maps"),
            QuickPinSite("trv_tripadvisor", "TripAdvisor", "tripadvisor.com", "https://www.tripadvisor.com/", "Travel & Maps"),
            QuickPinSite("trv_booking", "Booking.com", "booking.com", "https://www.booking.com/", "Travel & Maps"),
            QuickPinSite("trv_airbnb", "Airbnb", "airbnb.com", "https://www.airbnb.com/", "Travel & Maps"),
            QuickPinSite("trv_skyscanner", "Skyscanner", "skyscanner.com", "https://www.skyscanner.com/", "Travel & Maps"),
            QuickPinSite("trv_lonelyplanet", "Lonely Planet", "lonelyplanet.com", "https://www.lonelyplanet.com/", "Travel & Maps"),
            QuickPinSite("trv_expedia", "Expedia", "expedia.com", "https://www.expedia.com/", "Travel & Maps"),
            QuickPinSite("trv_rome2rio", "Rome2Rio", "rome2rio.com", "https://www.rome2rio.com/", "Travel & Maps"),
            QuickPinSite("trv_alltrails", "AllTrails", "alltrails.com", "https://www.alltrails.com/", "Travel & Maps"),
            QuickPinSite("trv_flightradar", "Flightradar24", "flightradar24.com", "https://www.flightradar24.com/", "Travel & Maps"),
            QuickPinSite("trv_wikivoyage", "Wikivoyage", "en.wikivoyage.org", "https://en.wikivoyage.org/", "Travel & Maps"),
            QuickPinSite("trv_kayak", "Kayak", "kayak.com", "https://www.kayak.com/", "Travel & Maps")
        )
    )

    fun getQuickPinsForCategory(
        category: QuickPinCategory,
        userBookmarks: List<LocalBookmarkEntity> = emptyList(),
        maxPins: Int = 12
    ): List<QuickPinSite> {
        if (category == QuickPinCategory.MY_PINS) {
            return buildHomeQuickPins(userBookmarks = userBookmarks, maxPins = maxPins.coerceAtLeast(8))
        }
        return categorizedPins[category].orEmpty().take(maxPins)
    }

    fun buildHomeQuickPins(
        userBookmarks: List<LocalBookmarkEntity>,
        maxPins: Int = 8
    ): List<QuickPinSite> {
        val seenDomains = LinkedHashSet<String>()
        val result = mutableListOf<QuickPinSite>()

        userBookmarks.forEach { bm ->
            if (result.size >= maxPins) return@forEach
            val host = extractHost(bm.url)
            if (host.isNotBlank() && seenDomains.add(host)) {
                result += QuickPinSite(
                    id = "bm_${bm.url.hashCode()}",
                    title = bm.title.trim().ifBlank { host.substringBefore('.').replaceFirstChar { it.uppercase() } }.take(18),
                    domain = host,
                    url = bm.url,
                    category = bm.folder.ifBlank { "Pinned" },
                    isUserBookmark = true
                )
            }
        }

        defaultHomePins.forEach { pin ->
            if (result.size >= maxPins) return@forEach
            val host = pin.domain.lowercase(Locale.US).removePrefix("www.")
            if (seenDomains.add(host)) {
                result += pin
            }
        }
        return result.take(maxPins)
    }

    fun buildRichSuggestions(
        rawInput: String,
        liveQuerySuggestions: List<String> = emptyList(),
        recentHistoryQueries: List<String> = emptyList(),
        maxItems: Int = 7
    ): List<RichAutocompleteItem> {
        val trimmed = rawInput.trim()
        if (trimmed.length < 2) return emptyList()
        val lower = trimmed.lowercase(Locale.US)
        val items = mutableListOf<RichAutocompleteItem>()
        val seenKeys = LinkedHashSet<String>()

        // 1. Instant Zero-Latency Answer Preview (Math, Unit Conversion, Instant Tools, Live Widget Intents)
        val fx = PivaLiveInstantWidgetsEngine.parseCurrencyIntent(trimmed)
        val instantTool = runCatching { InstantToolsAndOperatorsEngine.evaluateInstantTool(trimmed) }.getOrNull()
        if (fx != null) {
            val amtStr = if (fx.amount % 1.0 == 0.0) fx.amount.toInt().toString() else String.format(Locale.US, "%.2f", fx.amount)
            val previewText = instantTool?.primaryOutput?.takeIf { it.isNotBlank() }
                ?: "Convert $amtStr ${fx.fromCode} → ${fx.toCode}"
            items += RichAutocompleteItem(
                id = "fx_${fx.fromCode}_${fx.toCode}",
                kind = RichAutocompleteKind.INSTANT_ANSWER,
                primaryText = previewText,
                secondaryText = "Live Exchange Rate Widget • Real-time conversion",
                badgeLabel = "Live FX",
                queryToRun = trimmed
            )
            seenKeys.add("q:$lower")
        } else if (instantTool != null && instantTool.primaryOutput.isNotBlank()) {
            items += RichAutocompleteItem(
                id = "inst_${trimmed.hashCode()}",
                kind = RichAutocompleteKind.INSTANT_ANSWER,
                primaryText = instantTool.primaryOutput,
                secondaryText = "${instantTool.title} • Tap to open full details",
                badgeLabel = "Instant",
                queryToRun = trimmed
            )
            seenKeys.add("q:$lower")
        } else {
            val weatherCity = PivaLiveInstantWidgetsEngine.parseWeatherLocationIntent(trimmed)
            val sport = if (weatherCity == null) PivaLiveInstantWidgetsEngine.parseSportsIntent(trimmed) else null
            when {
                weatherCity != null -> {
                    items += RichAutocompleteItem(
                        id = "wx_${weatherCity.lowercase(Locale.US)}",
                        kind = RichAutocompleteKind.INSTANT_ANSWER,
                        primaryText = "5-Day Live Weather in $weatherCity",
                        secondaryText = "Open-Meteo Live Forecast • Current temp & wind",
                        badgeLabel = "Weather",
                        queryToRun = trimmed
                    )
                }
                sport != null -> {
                    items += RichAutocompleteItem(
                        id = "sp_${sport.name}",
                        kind = RichAutocompleteKind.INSTANT_ANSWER,
                        primaryText = "Live ${sport.label} Scoreboard",
                        secondaryText = "Real-time match scores & updates",
                        badgeLabel = "Live Score",
                        queryToRun = trimmed
                    )
                }
            }
        }

        // 2. Direct Typed URL or Domain Shortcut (e.g. "mayoclinic.org" or "https://...")
        val looksLikeDomain = Regex("""^(https?://)?[a-z0-9-]+(\.[a-z0-9-]+)+(/[^\s]*)?$""", RegexOption.IGNORE_CASE).matches(trimmed)
        if (looksLikeDomain && !trimmed.contains(' ')) {
            val normalizedUrl = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val host = extractHost(normalizedUrl)
            if (host.isNotBlank() && seenKeys.add("site:$host")) {
                items += RichAutocompleteItem(
                    id = "direct_url_$host",
                    kind = RichAutocompleteKind.DIRECT_SITE,
                    primaryText = "Open $host",
                    secondaryText = normalizedUrl,
                    badgeLabel = "Go to Site",
                    directUrl = normalizedUrl,
                    domain = host
                )
            }
        }

        // 3. Trusted Website Shortcuts matching prefix or alias (up to 2)
        val matchedSites = knownSites.filter { site ->
            site.name.lowercase(Locale.US).startsWith(lower) ||
                site.domain.lowercase(Locale.US).startsWith(lower) ||
                site.aliases.any { it.equals(lower, ignoreCase = true) || (lower.length >= 2 && it.startsWith(lower)) } ||
                (lower.length >= 3 && site.name.lowercase(Locale.US).contains(lower))
        }.take(2)

        matchedSites.forEach { site ->
            val host = site.domain.lowercase(Locale.US).removePrefix("www.")
            if (seenKeys.add("site:$host")) {
                val rankTag = PivaGlobalTopSitesRegistry.getTrafficRank(host)?.let { "Site #$it" } ?: "Site"
                items += RichAutocompleteItem(
                    id = "site_$host",
                    kind = RichAutocompleteKind.DIRECT_SITE,
                    primaryText = site.name,
                    secondaryText = "${site.domain} • ${site.category}",
                    badgeLabel = rankTag,
                    directUrl = site.url,
                    domain = site.domain
                )
            }
        }

        // 3b. Search all 65-Category Master Web Directory (~6,500 curated brands) in < 1ms
        if (PivaMasterDirectoryEngine.totalEntriesCount() > 0) {
            PivaMasterDirectoryEngine.searchDirectory(
                rawQuery = trimmed,
                maxResults = 3
            ).forEach { curated ->
                if (items.count { it.kind == RichAutocompleteKind.DIRECT_SITE } >= 3) return@forEach
                val host = curated.domain.lowercase(Locale.US).removePrefix("www.")
                if (seenKeys.add("site:$host")) {
                    items += RichAutocompleteItem(
                        id = "mdir_$host",
                        kind = RichAutocompleteKind.DIRECT_SITE,
                        primaryText = curated.brandName,
                        secondaryText = "${curated.hostPath} • ${curated.categoryName}",
                        badgeLabel = "Dir #${curated.rankInCategory}",
                        directUrl = curated.url,
                        domain = curated.domain
                    )
                }
            }
        }

        // 3c. Search all 12,000+ indexed global domains for additional instant site shortcuts
        if (items.count { it.kind == RichAutocompleteKind.DIRECT_SITE } < 3 && PivaGlobalTopSitesRegistry.totalIndexedSiteCount() > 0) {
            PivaGlobalTopSitesRegistry.searchIndexedSites(
                rawQuery = trimmed,
                maxResults = 3
            ).forEach { globalSite ->
                if (items.count { it.kind == RichAutocompleteKind.DIRECT_SITE } >= 3) return@forEach
                val host = globalSite.domain.lowercase(Locale.US).removePrefix("www.")
                if (seenKeys.add("site:$host")) {
                    items += RichAutocompleteItem(
                        id = "gsite_$host",
                        kind = RichAutocompleteKind.DIRECT_SITE,
                        primaryText = globalSite.displayName,
                        secondaryText = "${globalSite.domain} • ${globalSite.category}",
                        badgeLabel = "Rank #${globalSite.globalRank}",
                        directUrl = globalSite.url,
                        domain = globalSite.domain
                    )
                }
            }
        }

        // 4. 50-Vertical Traffic Directory or 65-Category Master Directory Shortcut (up to 1)
        val matchedVertical = PivaVerticalId.entries.firstOrNull { v ->
            v.shortLabel.lowercase(Locale.US).startsWith(lower) ||
                v.displayName.lowercase(Locale.US).startsWith(lower) ||
                v.id.lowercase(Locale.US).startsWith(lower) ||
                (lower.length >= 4 && v.displayName.lowercase(Locale.US).contains(lower))
        }
        if (matchedVertical != null && seenKeys.add("vert:${matchedVertical.id}")) {
            items += RichAutocompleteItem(
                id = "vert_${matchedVertical.id}",
                kind = RichAutocompleteKind.VERTICAL_TOPIC,
                primaryText = "Explore ${matchedVertical.displayName}",
                secondaryText = "Top 25 traffic-ranked websites & live crawl",
                badgeLabel = "Directory",
                verticalId = matchedVertical
            )
        } else {
            val matchedMasterCat = PivaMasterDirectoryEngine.searchCategories(trimmed, maxResults = 1).firstOrNull()
            if (matchedMasterCat != null && seenKeys.add("mcat:${matchedMasterCat.id}")) {
                items += RichAutocompleteItem(
                    id = "mcat_${matchedMasterCat.id}",
                    kind = RichAutocompleteKind.WEB_SUGGESTION,
                    primaryText = "Top ${matchedMasterCat.name} Sites",
                    secondaryText = "${matchedMasterCat.siteCount} curated websites",
                    badgeLabel = "Topic",
                    queryToRun = matchedMasterCat.name
                )
            }
        }

        // 5. Matching Recent History Queries (up to 2)
        recentHistoryQueries
            .filter { it.lowercase(Locale.US).contains(lower) && !it.equals(trimmed, ignoreCase = true) }
            .take(2)
            .forEach { hist ->
                if (items.size < maxItems && seenKeys.add("q:${hist.lowercase(Locale.US)}")) {
                    items += RichAutocompleteItem(
                        id = "hist_${hist.hashCode()}",
                        kind = RichAutocompleteKind.HISTORY_QUERY,
                        primaryText = hist,
                        secondaryText = "Recent search",
                        queryToRun = hist
                    )
                }
            }

        // 6. Live Web Autocomplete Suggestions
        liveQuerySuggestions.forEach { suggestion ->
            val clean = suggestion.trim()
            if (clean.isNotBlank() && items.size < maxItems && seenKeys.add("q:${clean.lowercase(Locale.US)}")) {
                items += RichAutocompleteItem(
                    id = "sug_${clean.hashCode()}",
                    kind = RichAutocompleteKind.WEB_SUGGESTION,
                    primaryText = clean,
                    secondaryText = "Search web",
                    queryToRun = clean
                )
            }
        }

        return items.take(maxItems)
    }

    private fun extractHost(rawUrl: String): String =
        rawUrl.lowercase(Locale.US)
            .substringAfter("://")
            .substringBefore("/")
            .substringBefore("?")
            .removePrefix("www.")
            .trim()
}
