package com.example.data

/**
 * Deterministic Zero-Latency NLP Query Intent, 22-Vertical Category Authority,
 * 120-Category Master Directory Alignment, Strict Off-Vertical Demotion,
 * Geo/Market Disambiguation, and Live Weather Location Analyzer for Piva Search.
 *
 * Ensures every search query routes to the exact domain experts for its category:
 * - Health & Medicine ("pneumonia", "cancer", "diabetes symptoms") -> Mayo Clinic, NIH MedlinePlus, PubMed, CDC, WHO, Cleveland Clinic (demotes Stack Overflow / GitHub / coding noise)
 * - Finance & Investing ("asset", "debt", "balance sheet", "NASDAQ") -> Investopedia, Bloomberg, Yahoo Finance, Corporate Finance Institute, Reuters, SEC, Morningstar (demotes Stack Overflow / coding noise)
 * - Photography & Visual Arts ("aperture", "shutter speed", "mirrorless camera") -> DPReview, PetaPixel, Photography Life, Fstoppers, B&H, DXOMARK
 * - Coding & Software Dev ("what is html", "kotlin coroutine", "nullpointerexception") -> W3Schools, GeeksforGeeks, MDN, Stack Overflow, GitHub, official docs
 * - Plus dedicated vertical authority & 120-category matching for Food/Cooking, Travel, Science/Space,
 *   Law/Legal, Education/Learning, Movies/Music/Media, Design/Architecture, Automotive, Gaming,
 *   Real Estate/Home, Business/Careers, Sports, Shopping, News, Weather, and Encyclopedia/Civics.
 */
enum class PivaNlpVertical(val badgeLabel: String) {
    CODING_TUTORIAL("Coding & Docs"),
    ENCYCLOPEDIC_CIVICS("Encyclopedia"),
    FINANCE_INVESTING("Finance & Markets"),
    HEALTH_MEDICAL("Health & Medicine"),
    SPORTS_LIVE("Sports"),
    SHOPPING_PRODUCTS("Shopping & Products"),
    COMMUNITY_QA("Community Q&A"),
    NEWS_CURRENT("Live News"),
    WEATHER_LIVE("Live Weather"),
    PHOTOGRAPHY_ARTS("Photography & Visual Arts"),
    FOOD_COOKING("Food & Recipes"),
    TRAVEL_PLACES("Travel & Places"),
    SCIENCE_SPACE("Science & Space"),
    LAW_LEGAL("Law & Legal"),
    EDUCATION_LEARNING("Education & Learning"),
    ENTERTAINMENT_MEDIA("Movies, Music & Media"),
    DESIGN_CREATIVE("Design & Architecture"),
    AUTOMOTIVE_VEHICLES("Automotive & Vehicles"),
    GAMING_ESPORTS("Gaming & Esports"),
    REAL_ESTATE_HOME("Home & Real Estate"),
    CAREER_BUSINESS("Business & Careers"),
    GENERAL_WEB("Open Web")
}

data class PivaNlpQueryAnalysis(
    val rawQuery: String,
    val coreSubject: String,
    val vertical: PivaNlpVertical,
    val effectiveRegion: SearchRegionFilter,
    val isExplicitGeoQuery: Boolean,
    val weatherLocationQuery: String?,
    val targetedAuthorityQuery: String?,
    val duckDuckGoRegionCode: String
)

object PivaNlpIntentAndGeoEngine {

    // --- Coding & Programming Tutorial Signals ---
    private val CODING_KEYWORDS = setOf(
        "html", "html5", "css", "css3", "javascript", "js", "typescript", "ts", "python",
        "java", "kotlin", "rust", "golang", "cpp", "csharp", "php", "ruby", "swift", "dart",
        "sql", "mysql", "postgresql", "mongodb", "sqlite", "react", "angular", "vue", "nextjs",
        "nodejs", "express", "django", "flask", "spring", "compose", "jetpack", "android",
        "flutter", "docker", "kubernetes", "git", "github", "gitlab", "linux", "bash", "regex",
        "json", "xml", "yaml", "http", "rest", "graphql", "api", "sdk", "algorithm", "dsa", "oop",
        "array", "hashmap", "linkedlist", "recursion", "pointer", "coroutine", "flexbox",
        "bootstrap", "tailwind", "webpack", "gradle", "compiler", "syntax", "coding",
        "programming", "dataframe", "pandas", "numpy", "tensorflow", "pytorch", "stackoverflow",
        "nullpointerexception", "segfault", "stacktrace", "debugging", "refactor", "microservice",
        "devops", "terraform", "ansible", "aws", "azure", "gcp", "firebase", "xcode", "vscode"
    )

    // --- Encyclopedic, Civics, Geography, National Parks, Laws & History Signals ---
    private val ENCYCLOPEDIC_CIVICS_SIGNALS = setOf(
        "constitution", "national park", "national parks", "wildlife", "sanctuary", "biosphere",
        "history of", "empire", "dynasty", "treaty", "parliament", "geography", "mountain",
        "everest", "himalaya", "river", "capital of", "president of", "prime minister",
        "world war", "revolution", "civilization", "ancient", "monument",
        "heritage", "unesco", "amendment", "2072", "republic", "province", "district", "flora",
        "fauna", "kingdom", "continent", "ocean", "biography"
    )

    // --- Finance, Accounting, Debt, Assets, Markets & Investing Signals ---
    private val FINANCE_KEYWORDS = setOf(
        "asset", "assets", "liability", "liabilities", "debt", "debts", "equity", "balance sheet",
        "income statement", "cash flow", "accounting", "bookkeeping", "ledger", "audit", "gaap",
        "ifrs", "depreciation", "amortization", "ebitda", "dividend", "dividends", "stock", "stocks",
        "stock market", "share", "shares", "shareholder", "market", "markets", "nasdaq", "nyse",
        "sp500", "s&p 500", "dow jones", "ftse", "nikkei", "sensex", "nifty", "nepse", "ipo", "etf",
        "mutual fund", "index fund", "bond", "bonds", "treasury", "yield", "inflation", "deflation",
        "cpi", "gdp", "recession", "federal reserve", "central bank", "interest rate", "interest",
        "compound interest", "apr", "apy", "emi", "sip", "loan", "loans", "mortgage", "mortgages", "refinance",
        "refinancing", "foreclosure", "home equity", "student loan", "national debt", "sovereign debt",
        "credit", "credit card", "credit score", "debit", "bank", "banking", "savings", "saving",
        "budget", "budgeting", "tax", "taxes", "taxation", "irs", "vat", "gst", "capital gains",
        "retirement", "401k", "roth ira", "pension", "insurance", "annuity", "forex", "currency",
        "exchange rate", "crypto", "bitcoin", "ethereum", "investing", "investment", "investor",
        "portfolio", "hedging", "derivatives", "options", "futures", "pe ratio", "eps", "roi", "roe",
        "wacc", "dcf", "npv", "irr", "valuation", "bull market", "bear market", "short selling",
        "hedge fund", "venture capital", "private equity", "trading", "broker", "brokerage",
        "revenue", "profit", "gross margin", "net income", "net worth", "liquidity", "solvency",
        "insolvency", "default", "bankruptcy", "collateral", "fintech", "finance", "financial",
        "economics", "economy", "monetary policy", "fiscal policy", "investopedia", "wealth",
        "fiduciary", "expense ratio", "debt-to-income", "creditworthiness", "underwriting"
    )

    // --- Health, Medicine, Diseases, Symptoms & Clinical Signals ---
    private val HEALTH_KEYWORDS = setOf(
        "health", "medical", "medicine", "symptom", "symptoms", "disease", "diseases", "syndrome",
        "treatment", "treatments", "therapy", "diagnosis", "prognosis", "vaccine", "vaccination",
        "infection", "infectious", "virus", "viral", "bacteria", "bacterial", "fungal", "fever",
        "cough", "headache", "migraine", "diabetes", "diabetic", "insulin", "glucose", "hypertension",
        "blood pressure", "cholesterol", "heart", "heart attack", "cardiac", "cardiology", "cancer",
        "tumor", "tumour", "oncology", "chemotherapy", "carcinoma", "leukemia", "lymphoma", "melanoma",
        "asthma", "allergy", "allergies", "arthritis", "anxiety", "depression", "insomnia", "vitamin",
        "vitamins", "nutrition", "diet", "kidney", "kidney stone", "liver", "thyroid", "hypothyroidism",
        "hyperthyroidism", "stroke", "covid", "flu", "influenza", "pneumonia", "bronchitis",
        "tuberculosis", "malaria", "dengue", "typhoid", "cholera", "hepatitis", "jaundice", "anemia",
        "sepsis", "antibiotic", "antibiotics", "dosage", "side effects", "clinic", "hospital",
        "doctor", "physician", "surgery", "surgeon", "pregnancy", "pregnant", "mental health",
        "immune", "immunity", "skin rash", "rash", "eczema", "psoriasis", "acne", "back pain",
        "chest pain", "shortness of breath", "sore throat", "diarrhea", "nausea", "vomiting",
        "fatigue", "dizziness", "vertigo", "fracture", "sprain", "alzheimer", "parkinson", "dementia",
        "epilepsy", "seizure", "appendicitis", "gastritis", "ulcer", "gerd", "acid reflux",
        "pcos", "endometriosis", "menopause", "osteoporosis", "lupus", "fibromyalgia", "celiac",
        "crohn", "ibs", "copd", "emphysema", "sinusitis", "tonsillitis", "conjunctivitis", "cataract",
        "glaucoma", "tinnitus", "sciatica", "hernia", "hemorrhoids", "gout", "autism", "adhd",
        "bipolar", "schizophrenia", "ptsd", "ocd", "obesity", "measles", "polio", "tetanus", "rabies",
        "hiv", "aids", "uti", "biopsy", "mri", "ct scan", "x-ray", "xray", "medication", "prescription",
        "pharmacist", "pediatrics", "neurology", "dermatology", "orthopedic", "psychiatry", "calories",
        "bmi", "wellness", "mayo clinic", "medlineplus", "pubmed", "webmd", "cleveland clinic"
    )

    // --- Photography & Visual Arts Signals ---
    private val PHOTOGRAPHY_KEYWORDS = setOf(
        "photography", "photographer", "photographers", "photograph", "dslr", "mirrorless",
        "camera lens", "lenses", "aperture", "f-stop", "shutter speed", "iso sensitivity",
        "exposure triangle", "bokeh", "depth of field", "focal length", "white balance",
        "raw photo", "lightroom", "photoshop", "portrait photography", "landscape photography",
        "street photography", "macro photography", "astrophotography", "wedding photography",
        "wildlife photography", "tripod", "gimbal", "canon eos", "nikon z", "sony alpha",
        "fujifilm", "leica", "hasselblad", "rule of thirds", "long exposure", "studio lighting",
        "flash photography", "strobe", "telephoto", "wide angle", "prime lens", "zoom lens",
        "dpreview", "petapixel", "fstoppers", "500px", "unsplash", "color grading", "raw editing"
    )

    // --- Food, Cooking & Recipes Signals ---
    private val FOOD_COOKING_KEYWORDS = setOf(
        "recipe", "recipes", "cooking", "cook", "bake", "baking", "ingredient", "ingredients",
        "cuisine", "dish", "dishes", "meal prep", "sourdough", "pasta", "curry", "biryani",
        "momo", "ramen", "sushi", "pizza dough", "bread recipe", "cake recipe", "marinade",
        "air fryer", "slow cooker", "instant pot", "grill", "bbq", "roast", "fermentation",
        "espresso", "coffee brewing", "pour over", "matcha", "cocktail", "pastry", "dessert",
        "vegan recipe", "vegetarian recipe", "keto recipe", "gluten free", "chef", "culinary",
        "seriouseats", "allrecipes", "bon appetit"
    )

    // --- Travel, Destinations & Hospitality Signals ---
    private val TRAVEL_KEYWORDS = setOf(
        "travel", "itinerary", "tourist", "tourism", "things to do in", "places to visit",
        "best time to visit", "flight", "flights", "airline", "hotel", "hotels", "resort",
        "hostel", "airbnb", "visa requirements", "passport", "backpacking", "trekking", "trek",
        "hiking trail", "road trip", "vacation", "holiday destination", "cruise", "beach resort",
        "city guide", "lonely planet", "tripadvisor", "annapurna circuit", "everest base camp"
    )

    // --- Science, Physics, Chemistry, Biology & Space Signals ---
    private val SCIENCE_SPACE_KEYWORDS = setOf(
        "physics", "quantum", "relativity", "thermodynamics", "electromagnetism", "chemistry",
        "molecule", "periodic table", "chemical reaction", "biology", "genetics", "dna", "rna",
        "crispr", "evolution", "photosynthesis", "mitosis", "ecosystem", "astronomy", "astrophysics",
        "black hole", "galaxy", "nebula", "exoplanet", "supernova", "nasa", "spacex", "james webb",
        "mars rover", "rocket launch", "satellite", "geology", "tectonic", "volcano", "earthquake",
        "climate change", "global warming", "renewable energy", "nuclear fusion", "particle physics",
        "cern", "dark matter", "dark energy", "calculus", "linear algebra", "statistics", "probability"
    )

    // --- Law, Legal, Courts & Government Signals ---
    private val LAW_LEGAL_KEYWORDS = setOf(
        "law", "laws", "legal", "lawsuit", "attorney", "lawyer", "court", "supreme court",
        "statute", "legislation", "contract law", "tort", "criminal law", "civil law", "copyright",
        "trademark", "patent", "intellectual property", "gdpr", "hipaa", "compliance", "regulation",
        "habeas corpus", "jurisdiction", "verdict", "subpoena", "bail", "parole", "divorce law",
        "tenant rights", "employment law", "labor law", "llc formation", "incorporation", "notary"
    )

    // --- Education, Exams, Study & Learning Signals ---
    private val EDUCATION_KEYWORDS = setOf(
        "course", "courses", "online course", "university", "college", "scholarship", "scholarships",
        "syllabus", "curriculum", "exam", "sat", "gre", "gmat", "ielts", "toefl", "mcat", "lsat",
        "upsc", "jee", "neet", "study guide", "flashcards", "textbook", "khan academy", "coursera",
        "edx", "mit ocw", "degree", "masters", "phd", "fellowship", "grammar", "vocabulary",
        "language learning", "learn spanish", "learn french", "learn japanese", "thesis"
    )

    // --- Movies, TV, Music, Books & Entertainment Signals ---
    private val ENTERTAINMENT_KEYWORDS = setOf(
        "movie", "movies", "film", "films", "cinema", "box office", "trailer", "cast of",
        "tv show", "tv series", "netflix", "anime", "manga", "imdb", "rotten tomatoes",
        "letterboxd", "oscar", "academy award", "album", "discography", "lyrics", "concert",
        "spotify", "billboard", "grammy", "novel", "book review", "bestseller", "goodreads",
        "author of", "soundtrack", "podcast episode", "standup comedy"
    )

    // --- Design, UI/UX, Typography & Architecture Signals ---
    private val DESIGN_KEYWORDS = setOf(
        "ui design", "ux design", "user interface", "user experience", "wireframe", "prototype",
        "typography", "font pairing", "color palette", "graphic design", "logo design", "branding",
        "figma", "adobe illustrator", "blender 3d", "motion graphics", "interior design",
        "architecture", "architectural", "floor plan", "minimalist design", "design system",
        "dribbble", "behance", "awwwards", "archdaily", "dezeen"
    )

    // --- Automotive & Vehicles Signals ---
    private val AUTOMOTIVE_KEYWORDS = setOf(
        "car", "cars", "suv", "sedan", "hatchback", "electric vehicle", "ev range", "tesla",
        "toyota", "honda", "bmw", "mercedes", "porsche", "ferrari", "ford", "hyundai", "kia",
        "motorcycle", "motorbike", "horsepower", "torque", "mpg", "mileage", "engine oil",
        "brake pads", "tire pressure", "car review", "kelley blue book", "car and driver"
    )

    // --- Gaming & Esports Signals ---
    private val GAMING_KEYWORDS = setOf(
        "video game", "gaming", "esports", "playstation", "ps5", "xbox", "nintendo switch",
        "steam", "pc game", "walkthrough", "boss guide", "patch notes", "tier list", "minecraft",
        "valorant", "counter-strike", "cs2", "dota", "league of legends", "fortnite", "elden ring",
        "gta", "cyberpunk", "zelda", "ign", "pcgamer", "metacritic", "fps", "rpg", "mmorpg"
    )

    // --- Real Estate, Home Improvement & DIY Signals ---
    private val REAL_ESTATE_KEYWORDS = setOf(
        "real estate", "house for sale", "apartments for rent", "home buying", "property value",
        "zillow", "realtor", "redfin", "home renovation", "remodel", "plumbing", "hvac",
        "roofing", "landscaping", "gardening", "diy project", "woodworking", "furniture",
        "smart home", "home decor", "kitchen remodel", "backyard"
    )

    // --- Career, Jobs, Business & Management Signals ---
    private val CAREER_BUSINESS_KEYWORDS = setOf(
        "resume", "cv template", "cover letter", "job interview", "interview questions",
        "career advice", "salary negotiation", "hiring", "remote jobs", "linkedin", "glassdoor",
        "indeed", "business plan", "startup", "marketing strategy", "seo", "copywriting",
        "product management", "project management", "agile", "scrum", "leadership", "supply chain",
        "harvard business review", "mckinsey", "b2b sales", "saas growth"
    )

    // --- Sports & Live Score Signals ---
    private val SPORTS_KEYWORDS = setOf(
        "sports", "sport", "cricket", "ipl", "t20", "odi", "test match", "wicket", "batsman",
        "bowler", "bcci", "icc", "ashes", "football", "soccer", "fifa", "uefa", "premier league",
        "champions league", "la liga", "world cup", "nba", "nfl", "mlb", "nhl", "tennis",
        "wimbledon", "us open", "formula 1", "f1", "motogp", "olympics", "boxing", "ufc", "mma",
        "match score", "live score", "fixtures", "standings", "points table", "tournament", "espn"
    )

    // --- Weather & Temperature Signals ---
    private val WEATHER_SIGNALS = setOf(
        "weather", "temperature", "temp", "forecast", "humidity", "rain today", "snow forecast",
        "wind speed", "uv index", "how hot", "how cold", "climate today", "aqi", "celsius", "fahrenheit"
    )

    // --- Community Q&A / Discussion Signals ---
    private val COMMUNITY_QA_PREFIXES = listOf(
        "why do ", "why does ", "why is ", "how do i ", "how can i ", "should i ", "is it worth ",
        "best ", "which ", "anyone ", "reddit ", "review of ", "opinion on ", "experience with ",
        " vs ", " versus ", "recommend ", "advice on ", "tips for "
    )

    // --- News Signals ---
    private val NEWS_KEYWORDS = setOf(
        "news", "today news", "breaking", "latest", "headlines", "headline", "today", "update",
        "updates", "election", "summit", "war", "policy", "announced", "report", "live updates",
        "bbc", "cnn", "cnbc", "abc news", "sky news", "aaj tak", "moneycontrol", "mint"
    )

    // --- Shopping & E-Commerce Product Signals ---
    private val SHOPPING_KEYWORDS = setOf(
        "buy", "price", "prices", "shop", "shopping", "store", "order", "deal", "deals",
        "discount", "cheapest", "best price", "amazon", "alibaba", "flipkart", "daraz",
        "hamrobazaar", "hamrobazar", "ebay", "aliexpress", "walmart", "product", "products",
        "specs", "specification", "unboxing", "smartphone", "laptop", "headphones", "earbuds",
        "smartwatch", "shoes", "sneakers", "refrigerator", "wholesale", "supplier"
    )

    // --- Social & Video Platform Signals ---
    private val SOCIAL_PLATFORM_KEYWORDS = setOf(
        "facebook", "youtube", "tiktok", "threads", "twitter", "reddit", "viral", "reel",
        "reels", "shorts", "podcast", "vlog", "channel", "post", "tweet", "trending"
    )

    // --- Strict Developer / Coding Domains (demoted when user searches Health, Finance, Photography, etc.) ---
    val DEVELOPER_ONLY_DOMAINS = setOf(
        "stackoverflow.com", "stackexchange.com", "serverfault.com", "superuser.com", "askubuntu.com",
        "github.com", "gitlab.com", "bitbucket.org", "w3schools.com", "geeksforgeeks.org",
        "tutorialspoint.com", "freecodecamp.org", "developer.mozilla.org", "developer.android.com",
        "kotlinlang.org", "docs.python.org", "doc.rust-lang.org", "react.dev", "nodejs.org",
        "go.dev", "npmjs.com", "pypi.org", "crates.io", "packagist.org", "rubygems.org",
        "news.ycombinator.com", "dev.to", "codepen.io", "codesandbox.io", "leetcode.com",
        "hackerrank.com", "javatpoint.com", "programiz.com", "baeldung.com", "cppreference.com"
    )

    // --- Trusted Vertical Authority Domains ---
    val CODING_AUTHORITY_DOMAINS = setOf(
        "w3schools.com", "geeksforgeeks.org", "developer.mozilla.org", "tutorialspoint.com",
        "freecodecamp.org", "stackoverflow.com", "kotlinlang.org", "developer.android.com",
        "docs.python.org", "doc.rust-lang.org", "react.dev", "nodejs.org", "go.dev",
        "learn.microsoft.com", "javatpoint.com", "programiz.com", "github.com", "dev.to",
        "baeldung.com", "cppreference.com"
    )

    val ENCYCLOPEDIC_AUTHORITY_DOMAINS = setOf(
        "en.wikipedia.org", "wikipedia.org", "britannica.com", "worldhistory.org",
        "nationalgeographic.com", "unesco.org", "smithsonianmag.com", "lawcommission.gov.np"
    )

    val FINANCE_AUTHORITY_DOMAINS = setOf(
        "investopedia.com", "britannica.com", "corporatefinanceinstitute.com", "investing.com", "cnbc.com",
        "reuters.com", "bloomberg.com", "finance.yahoo.com", "marketwatch.com", "wsj.com",
        "ft.com", "nasdaq.com", "morningstar.com", "fool.com", "nerdwallet.com", "bankrate.com",
        "consumerfinance.gov", "sec.gov", "federalreserve.gov", "imf.org", "worldbank.org", "economist.com",
        "barrons.com", "seekingalpha.com", "forbes.com", "businessinsider.com", "fidelity.com",
        "vanguard.com", "schwab.com", "moneycontrol.com", "livemint.com", "zerodha.com",
        "groww.in", "sharesansar.com", "merolagani.com", "nepalstock.com", "nepsealpha.com",
        "nrb.org.np", "irs.gov"
    )

    val HEALTH_AUTHORITY_DOMAINS = setOf(
        "mayoclinic.org", "medlineplus.gov", "ncbi.nlm.nih.gov", "pubmed.ncbi.nlm.nih.gov",
        "pmc.ncbi.nlm.nih.gov", "nih.gov", "europepmc.org", "my.clevelandclinic.org",
        "clevelandclinic.org", "who.int", "cdc.gov", "nhs.uk", "webmd.com", "healthline.com",
        "hopkinsmedicine.org", "health.harvard.edu", "medicalnewstoday.com", "cancer.org",
        "cancer.gov", "lung.org", "heart.org", "diabetes.org", "msdmanuals.com", "merckmanuals.com",
        "bmj.com", "thelancet.com", "nejm.org", "jamanetwork.com", "uptodate.com", "drugs.com",
        "rxlist.com", "verywellhealth.com", "stanfordhealthcare.org", "mountsinai.org", "fda.gov"
    )

    val PHOTOGRAPHY_AUTHORITY_DOMAINS = setOf(
        "dpreview.com", "petapixel.com", "photographylife.com", "fstoppers.com", "bhphotovideo.com",
        "dxomark.com", "digitalcameraworld.com", "shotkit.com", "500px.com", "flickr.com",
        "unsplash.com", "pexels.com", "adobe.com", "slrlounge.com", "digital-photography-school.com",
        "cambridgeincolour.com", "imaging-resource.com", "adorama.com", "kenrockwell.com",
        "canon.com", "nikonusa.com", "sony.com", "fujifilm-x.com"
    )

    val FOOD_COOKING_AUTHORITY_DOMAINS = setOf(
        "seriouseats.com", "allrecipes.com", "bonappetit.com", "bbcgoodfood.com", "epicurious.com",
        "foodnetwork.com", "cooking.nytimes.com", "simplyrecipes.com", "delish.com", "tasty.co",
        "tasteatlas.com", "kingarthurbaking.com", "recipetineats.com", "budgetbytes.com",
        "loveandlemons.com", "minimalistbaker.com", "thekitchn.com", "americastestkitchen.com"
    )

    val TRAVEL_AUTHORITY_DOMAINS = setOf(
        "lonelyplanet.com", "tripadvisor.com", "en.wikivoyage.org", "wikivoyage.org",
        "nationalgeographic.com", "cntraveler.com", "travelandleisure.com", "nomadicmatt.com",
        "rome2rio.com", "booking.com", "expedia.com", "skyscanner.com", "kayak.com",
        "alltrails.com", "atlasobscura.com", "frommers.com", "fodors.com", "ntb.gov.np"
    )

    val SCIENCE_SPACE_AUTHORITY_DOMAINS = setOf(
        "nasa.gov", "nature.com", "science.org", "scientificamerican.com", "quantamagazine.org",
        "space.com", "sciencedaily.com", "phys.org", "newscientist.com", "nationalgeographic.com",
        "esa.int", "cern.ch", "arxiv.org", "cell.com", "pnas.org", "smithsonianmag.com",
        "livescience.com", "popularmechanics.com", "noaa.gov", "usgs.gov"
    )

    val LAW_LEGAL_AUTHORITY_DOMAINS = setOf(
        "law.cornell.edu", "justia.com", "findlaw.com", "nolo.com", "supremecourt.gov",
        "oyez.org", "congress.gov", "legislation.gov.uk", "eur-lex.europa.eu", "americanbar.org",
        "lawcommission.gov.np", "supremecourt.gov.np", "indiankanoon.org", "courtlistener.com",
        "scotusblog.com", "lexisnexis.com", "westlaw.com"
    )

    val EDUCATION_AUTHORITY_DOMAINS = setOf(
        "khanacademy.org", "coursera.org", "edx.org", "ocw.mit.edu", "britannica.com",
        "ted.com", "openstax.org", "wolframalpha.com", "brilliant.org", "duolingo.com",
        "sparknotes.com", "quizlet.com", "scholar.google.com", "jstor.org", "stanford.edu",
        "harvard.edu", "ox.ac.uk", "cam.ac.uk", "en.wikipedia.org"
    )

    val ENTERTAINMENT_AUTHORITY_DOMAINS = setOf(
        "imdb.com", "rottentomatoes.com", "letterboxd.com", "metacritic.com", "goodreads.com",
        "allmusic.com", "pitchfork.com", "billboard.com", "rollingstone.com", "variety.com",
        "hollywoodreporter.com", "indiewire.com", "myanimelist.net", "anilist.co", "genius.com",
        "discogs.com", "spotify.com"
    )

    val DESIGN_AUTHORITY_DOMAINS = setOf(
        "nngroup.com", "smashingmagazine.com", "behance.net", "dribbble.com", "awwwards.com",
        "archdaily.com", "dezeen.com", "figma.com", "m3.material.io", "fonts.google.com",
        "adobe.com", "creativebloq.com", "itsnicethat.com", "uxdesign.cc", "architecturaldigest.com"
    )

    val AUTOMOTIVE_AUTHORITY_DOMAINS = setOf(
        "caranddriver.com", "motortrend.com", "edmunds.com", "kbb.com", "topgear.com",
        "autocar.co.uk", "autoblog.com", "jalopnik.com", "electrek.co", "insideevs.com",
        "consumerreports.org", "iihs.org", "nhtsa.gov"
    )

    val GAMING_AUTHORITY_DOMAINS = setOf(
        "ign.com", "pcgamer.com", "gamespot.com", "eurogamer.net", "polygon.com", "kotaku.com",
        "metacritic.com", "opencritic.com", "store.steampowered.com", "hltv.org", "liquipedia.net",
        "fandom.com", "howlongtobeat.com", "rockpapershotgun.com", "dexerto.com"
    )

    val REAL_ESTATE_AUTHORITY_DOMAINS = setOf(
        "zillow.com", "realtor.com", "redfin.com", "trulia.com", "houzz.com", "thisoldhouse.com",
        "thespruce.com", "bobvila.com", "familyhandyman.com", "architecturaldigest.com",
        "apartments.com", "bhg.com", "hgtv.com"
    )

    val CAREER_BUSINESS_AUTHORITY_DOMAINS = setOf(
        "linkedin.com", "hbr.org", "glassdoor.com", "indeed.com", "forbes.com", "inc.com",
        "fastcompany.com", "entrepreneur.com", "mckinsey.com", "bcg.com", "bain.com",
        "shrm.org", "themuse.com", "bls.gov", "ycombinator.com", "moz.com", "ahrefs.com"
    )

    val SPORTS_AUTHORITY_DOMAINS = setOf(
        "espncricinfo.com", "crictracker.com", "cricbuzz.com", "espn.com", "bbc.com", "bbc.co.uk",
        "skysports.com", "news.sky.com", "icc-cricket.com", "fifa.com", "nba.com", "nfl.com",
        "formula1.com", "bleacherreport.com", "cbssports.com", "foxsports.com", "goal.com", "theathletic.com"
    )

    val NEWS_AUTHORITY_DOMAINS = setOf(
        "bbc.com", "bbc.co.uk", "cnn.com", "cnbc.com", "abcnews.go.com", "news.sky.com", "sky.com",
        "aajtak.in", "moneycontrol.com", "livemint.com", "reuters.com", "apnews.com",
        "theguardian.com", "nytimes.com", "ndtv.com", "thehindu.com", "indianexpress.com",
        "kathmandupost.com", "onlinekhabar.com", "setopati.com"
    )

    val SHOPPING_AUTHORITY_DOMAINS = setOf(
        "amazon.com", "amazon.in", "alibaba.com", "flipkart.com", "daraz.com.np", "daraz.pk",
        "hamrobazaar.com", "ebay.com", "aliexpress.com", "walmart.com", "bestbuy.com",
        "myntra.com", "etsy.com", "newegg.com", "wirecutter.com", "rtings.com"
    )

    val COMMUNITY_SOCIAL_DOMAINS = setOf(
        "reddit.com", "old.reddit.com", "quora.com", "x.com", "twitter.com", "facebook.com",
        "youtube.com", "tiktok.com", "threads.net", "linkedin.com", "medium.com",
        "bsky.app", "mastodon.social"
    )

    // --- Regional Domain & Market Maps for Strict Geo Disambiguation ---
    private val NEPAL_DOMAINS = setOf(
        "onlinekhabar.com", "kathmandupost.com", "setopati.com", "ekantipur.com", "myrepublica.nagariknetwork.com",
        "thehimalayantimes.com", "ratopati.com", "annapurnapost.com", "sharesansar.com", "merolagani.com",
        "nepalstock.com", "nepalstock.com.np", "nepsealpha.com", "nrb.org.np", "nepal.gov.np", "lawcommission.gov.np",
        "supremecourt.gov.np", "dnpwc.gov.np", "ntb.gov.np", "hamropatro.com", "daraz.com.np", "hamrobazaar.com"
    )

    private val INDIA_DOMAINS = setOf(
        "aajtak.in", "ndtv.com", "timesofindia.indiatimes.com", "hindustantimes.com", "thehindu.com",
        "indianexpress.com", "moneycontrol.com", "livemint.com", "economictimes.indiatimes.com",
        "groww.in", "zerodha.com", "nseindia.com", "bseindia.com", "india.gov.in", "pib.gov.in",
        "flipkart.com", "amazon.in", "indiankanoon.org"
    )

    private val USA_DOMAINS = setOf(
        "nasdaq.com", "nyse.com", "cnbc.com", "cnn.com", "apnews.com", "npr.org", "nytimes.com",
        "washingtonpost.com", "wsj.com", "marketwatch.com", "finance.yahoo.com", "bloomberg.com",
        "reuters.com", "usatoday.com", "abcnews.go.com", "cbsnews.com", "nbcnews.com", "usa.gov",
        "sec.gov", "federalreserve.gov", "whitehouse.gov", "espn.com", "amazon.com", "irs.gov"
    )

    private val UK_DOMAINS = setOf(
        "bbc.co.uk", "bbc.com", "theguardian.com", "telegraph.co.uk", "independent.co.uk",
        "news.sky.com", "sky.com", "skysports.com", "ft.com", "gov.uk", "nhs.uk", "legislation.gov.uk"
    )

    private val NEPAL_QUERY_MARKERS = listOf(
        "nepal", "nepali", "kathmandu", "pokhara", "lalitpur", "biratnagar", "chitwan",
        "sagarmatha", "nepse", "2072", "npr", "nrb", "himalaya nepal", "lumbini", "mustang", "annapurna"
    )

    private val USA_QUERY_MARKERS = listOf(
        "usa", "u.s.", "u.s.a", "united states", "america", "american", "washington dc",
        "new york", "california", "texas", "nasdaq", "nyse", "s&p 500", "sp500", "dow jones",
        "wall street", "fed rate", "federal reserve", "sec filing", "white house", "us stock",
        "us market", "us news", "silicon valley", "nfl", "nba", "mlb"
    )

    private val INDIA_QUERY_MARKERS = listOf(
        "india", "indian", "new delhi", "mumbai", "bengaluru", "bangalore", "sensex",
        "nifty", "nse", "bse", "rbi", "sebi", "rupee", "inr", "bcci", "lok sabha"
    )

    private val UK_QUERY_MARKERS = listOf(
        "uk", "u.k.", "united kingdom", "britain", "british", "london", "england", "ftse",
        "bank of england", "nhs", "westminster", "premier league"
    )

    private val JAPAN_QUERY_MARKERS = listOf(
        "japan", "japanese", "tokyo", "osaka", "kyoto", "nikkei", "yen", "bank of japan"
    )

    private val EUROPE_QUERY_MARKERS = listOf(
        "europe", "european union", "eu ", "eurozone", "ecb", "germany", "france", "berlin", "paris", "dax"
    )

    /**
     * Maps every semantic NLP vertical directly to its matching category IDs inside our
     * 120-category Master Web Directory (~12,069 curated sites).
     */
    fun mappedMasterDirectoryCategoryIds(vertical: PivaNlpVertical): Set<Int> = when (vertical) {
        PivaNlpVertical.HEALTH_MEDICAL -> setOf(2, 35, 42, 66, 80, 105)
        PivaNlpVertical.FINANCE_INVESTING -> setOf(1, 31, 50, 52, 62, 107, 112, 117)
        PivaNlpVertical.CODING_TUTORIAL -> setOf(4, 5, 17, 32, 34, 36, 47, 68, 71, 78, 96, 102, 103, 108, 111, 116, 118, 119)
        PivaNlpVertical.PHOTOGRAPHY_ARTS -> setOf(23, 86)
        PivaNlpVertical.FOOD_COOKING -> setOf(18, 64, 76, 84, 92)
        PivaNlpVertical.TRAVEL_PLACES -> setOf(10, 63, 85)
        PivaNlpVertical.SCIENCE_SPACE -> setOf(14, 39, 40, 41, 58, 69, 75, 77, 97)
        PivaNlpVertical.LAW_LEGAL -> setOf(25, 49, 82, 114, 115)
        PivaNlpVertical.EDUCATION_LEARNING -> setOf(3, 22, 45, 67)
        PivaNlpVertical.ENTERTAINMENT_MEDIA -> setOf(12, 13, 60, 73, 74, 83, 91, 98, 110, 120)
        PivaNlpVertical.DESIGN_CREATIVE -> setOf(6, 38, 100)
        PivaNlpVertical.AUTOMOTIVE_VEHICLES -> setOf(24, 72)
        PivaNlpVertical.GAMING_ESPORTS -> setOf(11, 70, 109, 113)
        PivaNlpVertical.REAL_ESTATE_HOME -> setOf(20, 30, 53, 81, 93)
        PivaNlpVertical.CAREER_BUSINESS -> setOf(7, 15, 16, 33, 51, 87)
        PivaNlpVertical.SPORTS_LIVE -> setOf(19, 70)
        PivaNlpVertical.SHOPPING_PRODUCTS -> setOf(8, 37, 59, 65)
        PivaNlpVertical.NEWS_CURRENT -> setOf(9, 91)
        PivaNlpVertical.WEATHER_LIVE -> setOf(99)
        PivaNlpVertical.ENCYCLOPEDIC_CIVICS -> setOf(29, 61, 82)
        PivaNlpVertical.COMMUNITY_QA -> setOf(21)
        PivaNlpVertical.GENERAL_WEB -> emptySet()
    }

    /**
     * Strict Intent Gate for Developer/Coding Live Sources (Stack Overflow, GitHub, Hacker News).
     * Prevents Stack Overflow & GitHub from polluting Health ("pneumonia", "cancer"),
     * Finance ("asset", "debt"), Photography, Cooking, Travel, Law, Sports, and general queries.
     */
    fun shouldQueryCodingDeveloperNodes(analysis: PivaNlpQueryAnalysis): Boolean {
        if (analysis.vertical == PivaNlpVertical.CODING_TUTORIAL) return true
        val lower = analysis.rawQuery.lowercase()
        val tokens = lower.split(Regex("[^a-z0-9\\+\\#]+")).filter { it.isNotBlank() }
        if (lower.contains("!so") || lower.contains("!gh") || lower.contains("!code") ||
            lower.contains("site:stackoverflow") || lower.contains("site:github") ||
            lower.contains("stackoverflow") || lower.contains("github")
        ) {
            return true
        }
        return tokens.any { it in CODING_KEYWORDS }
    }

    /**
     * Returns true when a domain belongs to a developer/coding Q&A or repository platform
     * that should be strongly demoted on non-coding queries (Health, Finance, Photography, etc.).
     */
    fun isDeveloperOnlyDomain(domain: String, sourceNode: String = ""): Boolean {
        val host = domain.trim().lowercase().removePrefix("www.").removePrefix("m.")
        val src = sourceNode.lowercase()
        if (src.contains("stackoverflow") || src.contains("stack overflow") || src.contains("github") || src.contains("hacker news")) {
            return true
        }
        return DEVELOPER_ONLY_DOMAINS.any { d -> host == d || host.endsWith(".$d") }
    }

    /**
     * Full NLP analysis of a search query: detects semantic vertical across 22 domains,
     * normalizes common domain typos (e.g., "assist debt" -> finance), detects explicit vs.
     * fallback region, live weather location, and a targeted authority-domain query.
     */
    fun analyzeQuery(
        rawQuery: String,
        selectedRegion: SearchRegionFilter = SearchRegionFilter.GLOBAL
    ): PivaNlpQueryAnalysis {
        val cleaned = rawQuery.trim()
        val lower = cleaned.lowercase()
        val coreSubject = Bm25RankingEngine.extractCoreSubject(cleaned).ifBlank { cleaned }
        val lowerCore = coreSubject.lowercase()
        val tokens = lower.split(Regex("[^a-z0-9\\+\\#\\-]+")).filter { it.isNotBlank() }

        // 1. Geo / Market Disambiguation: explicit query location/market ALWAYS overrides user region
        val explicitRegion = detectExplicitRegion(lower)
        val effectiveRegion = explicitRegion ?: selectedRegion

        // 2. Live Weather / Temperature Detection
        val weatherLocation = extractWeatherLocationQuery(cleaned, effectiveRegion)

        // 3. Semantic Vertical Classification across all 22 categories
        val vertical = classifyVertical(lower, lowerCore, tokens, weatherLocation != null)

        // 4. Targeted Authority Query for Live Open-Web Crawler
        val targetedAuthorityQuery = buildTargetedAuthorityQuery(
            vertical = vertical,
            coreSubject = coreSubject,
            effectiveRegion = effectiveRegion
        )

        val ddgRegion = when (effectiveRegion) {
            SearchRegionFilter.USA -> "us-en"
            SearchRegionFilter.UK -> "uk-en"
            SearchRegionFilter.INDIA -> "in-en"
            SearchRegionFilter.JAPAN -> "jp-jp"
            SearchRegionFilter.EUROPE -> "de-en"
            SearchRegionFilter.NEPAL -> "wt-wt"
            SearchRegionFilter.GLOBAL -> "wt-wt"
        }

        return PivaNlpQueryAnalysis(
            rawQuery = cleaned,
            coreSubject = coreSubject,
            vertical = vertical,
            effectiveRegion = effectiveRegion,
            isExplicitGeoQuery = explicitRegion != null,
            weatherLocationQuery = weatherLocation,
            targetedAuthorityQuery = targetedAuthorityQuery,
            duckDuckGoRegionCode = ddgRegion
        )
    }

    fun detectExplicitRegion(lowerQuery: String): SearchRegionFilter? {
        fun hasAny(markers: List<String>): Boolean = markers.any { marker ->
            if (marker.length <= 3 && !marker.contains(' ')) {
                Regex("\\b${Regex.escape(marker)}\\b").containsMatchIn(lowerQuery)
            } else {
                lowerQuery.contains(marker)
            }
        }
        return when {
            hasAny(USA_QUERY_MARKERS) -> SearchRegionFilter.USA
            hasAny(NEPAL_QUERY_MARKERS) -> SearchRegionFilter.NEPAL
            hasAny(INDIA_QUERY_MARKERS) -> SearchRegionFilter.INDIA
            hasAny(UK_QUERY_MARKERS) -> SearchRegionFilter.UK
            hasAny(JAPAN_QUERY_MARKERS) -> SearchRegionFilter.JAPAN
            hasAny(EUROPE_QUERY_MARKERS) -> SearchRegionFilter.EUROPE
            else -> null
        }
    }

    fun extractWeatherLocationQuery(
        rawQuery: String,
        effectiveRegion: SearchRegionFilter
    ): String? {
        val lower = rawQuery.trim().lowercase()
        val isWeatherQuery = WEATHER_SIGNALS.any { lower.contains(it) }
        if (!isWeatherQuery) return null

        val stripped = lower
            .replace(
                Regex("\\b(current|today|todays|today's|live|now|local|what|is|the|in|at|for|of|weather|temperature|temp|forecast|humidity|rain|snow|wind|speed|climate|celsius|fahrenheit|outside|right|degrees|degree)\\b"),
                " "
            )
            .replace(Regex("[^a-z0-9\\s,-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (stripped.length >= 2) {
            return stripped.split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }

        return when (effectiveRegion) {
            SearchRegionFilter.NEPAL -> "Kathmandu"
            SearchRegionFilter.INDIA -> "New Delhi"
            SearchRegionFilter.USA -> "New York"
            SearchRegionFilter.UK -> "London"
            SearchRegionFilter.EUROPE -> "Berlin"
            SearchRegionFilter.JAPAN -> "Tokyo"
            SearchRegionFilter.GLOBAL -> "Kathmandu"
        }
    }

    private fun countHits(keywords: Set<String>, lower: String, tokens: List<String>): Int {
        var hits = 0
        for (kw in keywords) {
            val matched = if (kw.contains(' ') || kw.contains('-')) {
                lower.contains(kw)
            } else {
                tokens.contains(kw) || (kw.length >= 6 && tokens.any { it.startsWith(kw) })
            }
            if (matched) hits += if (kw.contains(' ')) 2 else 1
        }
        return hits
    }

    private fun classifyVertical(
        lower: String,
        lowerCore: String,
        tokens: List<String>,
        isWeather: Boolean
    ): PivaNlpVertical {
        if (isWeather) return PivaNlpVertical.WEATHER_LIVE

        val codingHits = countHits(CODING_KEYWORDS, lower, tokens) +
            (if (lower.contains("html") || lower.contains("css") || lower.contains("javascript") || lower.contains("sql")) 2 else 0)
        val financeHits = countHits(FINANCE_KEYWORDS, lower, tokens) +
            (if (lower.contains("assist") && (lower.contains("debt") || lower.contains("liabilit") || lower.contains("financ"))) 2 else 0)
        val healthHits = countHits(HEALTH_KEYWORDS, lower, tokens)
        val sportsHits = countHits(SPORTS_KEYWORDS, lower, tokens)
        val photographyHits = countHits(PHOTOGRAPHY_KEYWORDS, lower, tokens) +
            (if (tokens.contains("camera") && (tokens.contains("lens") || tokens.contains("aperture") || tokens.contains("iso") || tokens.contains("shutter") || tokens.contains("photo") || tokens.contains("photography"))) 2 else 0)
        val foodHits = countHits(FOOD_COOKING_KEYWORDS, lower, tokens)
        val travelHits = countHits(TRAVEL_KEYWORDS, lower, tokens)
        val scienceHits = countHits(SCIENCE_SPACE_KEYWORDS, lower, tokens)
        val lawHits = countHits(LAW_LEGAL_KEYWORDS, lower, tokens)
        val educationHits = countHits(EDUCATION_KEYWORDS, lower, tokens)
        val entertainmentHits = countHits(ENTERTAINMENT_KEYWORDS, lower, tokens)
        val designHits = countHits(DESIGN_KEYWORDS, lower, tokens)
        val autoHits = countHits(AUTOMOTIVE_KEYWORDS, lower, tokens)
        val gamingHits = countHits(GAMING_KEYWORDS, lower, tokens)
        val realEstateHits = countHits(REAL_ESTATE_KEYWORDS, lower, tokens)
        val careerHits = countHits(CAREER_BUSINESS_KEYWORDS, lower, tokens)
        val civicsHits = ENCYCLOPEDIC_CIVICS_SIGNALS.count { lower.contains(it) }
        val shoppingHits = countHits(SHOPPING_KEYWORDS, lower, tokens)
        val socialHits = countHits(SOCIAL_PLATFORM_KEYWORDS, lower, tokens)
        val newsHits = countHits(NEWS_KEYWORDS, lower, tokens)
        val isQuestionOrCommunity = COMMUNITY_QA_PREFIXES.any { lower.startsWith(it) || lower.contains(it) } ||
            socialHits >= 1

        // 1. Civics/Constitution/National Parks cleanly prioritize Wikipedia/Britannica/.gov
        if (civicsHits >= 1 && codingHits == 0 && financeHits == 0 && sportsHits == 0 &&
            healthHits == 0 && shoppingHits == 0 && lawHits == 0
        ) {
            return PivaNlpVertical.ENCYCLOPEDIC_CIVICS
        }

        // 2. Score all specialist domain verticals and pick the strongest genuine match
        val specialistScores = listOf(
            PivaNlpVertical.HEALTH_MEDICAL to healthHits,
            PivaNlpVertical.FINANCE_INVESTING to financeHits,
            PivaNlpVertical.SPORTS_LIVE to sportsHits,
            PivaNlpVertical.PHOTOGRAPHY_ARTS to photographyHits,
            PivaNlpVertical.FOOD_COOKING to foodHits,
            PivaNlpVertical.TRAVEL_PLACES to travelHits,
            PivaNlpVertical.SCIENCE_SPACE to scienceHits,
            PivaNlpVertical.LAW_LEGAL to lawHits,
            PivaNlpVertical.DESIGN_CREATIVE to designHits,
            PivaNlpVertical.AUTOMOTIVE_VEHICLES to autoHits,
            PivaNlpVertical.GAMING_ESPORTS to gamingHits,
            PivaNlpVertical.REAL_ESTATE_HOME to realEstateHits,
            PivaNlpVertical.ENTERTAINMENT_MEDIA to entertainmentHits,
            PivaNlpVertical.EDUCATION_LEARNING to educationHits,
            PivaNlpVertical.CAREER_BUSINESS to careerHits,
            PivaNlpVertical.SHOPPING_PRODUCTS to if (lower.contains("stock price") || lower.contains("share price")) 0 else shoppingHits,
            PivaNlpVertical.CODING_TUTORIAL to codingHits
        )

        val topSpecialist = specialistScores.maxByOrNull { it.second }
        if (topSpecialist != null && topSpecialist.second > 0) {
            // If explicit breaking/today news overrides a single weak keyword (e.g. "India today news"), prefer NEWS_CURRENT
            val explicitNewsIntent = newsHits >= 1 && (lower.contains("news") || lower.contains("breaking") || lower.contains("headlines") ||
                lower.contains("bbc") || lower.contains("cnn") || lower.contains("sky news") || lower.contains("abc news") || lower.contains("aaj tak"))
            if (explicitNewsIntent && topSpecialist.first != PivaNlpVertical.SPORTS_LIVE &&
                topSpecialist.first != PivaNlpVertical.HEALTH_MEDICAL &&
                topSpecialist.first != PivaNlpVertical.FINANCE_INVESTING &&
                topSpecialist.second <= 1
            ) {
                return PivaNlpVertical.NEWS_CURRENT
            }
            return topSpecialist.first
        }

        if (newsHits >= 1 && (lower.contains("news") || lower.contains("today") || lower.contains("breaking") || lower.contains("latest") ||
                lower.contains("bbc") || lower.contains("cnn") || lower.contains("cnbc") ||
                lower.contains("sky news") || lower.contains("abc news") || lower.contains("aaj tak"))
        ) {
            return PivaNlpVertical.NEWS_CURRENT
        }
        if (isQuestionOrCommunity) {
            return PivaNlpVertical.COMMUNITY_QA
        }
        if (lower.startsWith("what is ") || lower.startsWith("who is ") || lower.startsWith("define ") || lowerCore.split(" ").size <= 2) {
            return PivaNlpVertical.ENCYCLOPEDIC_CIVICS
        }
        return PivaNlpVertical.GENERAL_WEB
    }

    private fun buildTargetedAuthorityQuery(
        vertical: PivaNlpVertical,
        coreSubject: String,
        effectiveRegion: SearchRegionFilter
    ): String? {
        val topic = coreSubject.trim().take(70)
        if (topic.isBlank()) return null
        return when (vertical) {
            PivaNlpVertical.CODING_TUTORIAL ->
                "$topic (site:w3schools.com OR site:geeksforgeeks.org OR site:tutorialspoint.com OR site:stackoverflow.com OR site:developer.mozilla.org)"
            PivaNlpVertical.FINANCE_INVESTING -> when (effectiveRegion) {
                SearchRegionFilter.NEPAL -> "$topic (site:investopedia.com OR site:britannica.com OR site:sharesansar.com OR site:merolagani.com OR site:nerdwallet.com)"
                SearchRegionFilter.INDIA -> "$topic (site:investopedia.com OR site:britannica.com OR site:moneycontrol.com OR site:livemint.com OR site:investing.com)"
                SearchRegionFilter.USA -> "$topic (site:investopedia.com OR site:britannica.com OR site:nerdwallet.com OR site:bankrate.com OR site:consumerfinance.gov OR site:reuters.com)"
                else -> "$topic (site:investopedia.com OR site:britannica.com OR site:nerdwallet.com OR site:bankrate.com OR site:corporatefinanceinstitute.com OR site:reuters.com)"
            }
            PivaNlpVertical.HEALTH_MEDICAL ->
                "$topic (site:mayoclinic.org OR site:medlineplus.gov OR site:clevelandclinic.org OR site:cdc.gov OR site:who.int OR site:britannica.com OR site:webmd.com)"
            PivaNlpVertical.PHOTOGRAPHY_ARTS ->
                "$topic (site:dpreview.com OR site:petapixel.com OR site:photographylife.com OR site:fstoppers.com OR site:digitalcameraworld.com)"
            PivaNlpVertical.FOOD_COOKING ->
                "$topic (site:seriouseats.com OR site:allrecipes.com OR site:bonappetit.com OR site:bbcgoodfood.com OR site:simplyrecipes.com)"
            PivaNlpVertical.TRAVEL_PLACES ->
                "$topic (site:lonelyplanet.com OR site:tripadvisor.com OR site:en.wikivoyage.org OR site:nationalgeographic.com OR site:cntraveler.com)"
            PivaNlpVertical.SCIENCE_SPACE ->
                "$topic (site:nasa.gov OR site:nature.com OR site:scientificamerican.com OR site:quantamagazine.org OR site:space.com OR site:sciencedaily.com)"
            PivaNlpVertical.LAW_LEGAL -> when (effectiveRegion) {
                SearchRegionFilter.NEPAL -> "$topic (site:lawcommission.gov.np OR site:supremecourt.gov.np OR site:law.cornell.edu)"
                SearchRegionFilter.INDIA -> "$topic (site:indiankanoon.org OR site:law.cornell.edu OR site:justia.com)"
                else -> "$topic (site:law.cornell.edu OR site:justia.com OR site:findlaw.com OR site:nolo.com)"
            }
            PivaNlpVertical.EDUCATION_LEARNING ->
                "$topic (site:khanacademy.org OR site:britannica.com OR site:coursera.org OR site:ocw.mit.edu OR site:openstax.org)"
            PivaNlpVertical.ENTERTAINMENT_MEDIA ->
                "$topic (site:imdb.com OR site:rottentomatoes.com OR site:letterboxd.com OR site:goodreads.com OR site:pitchfork.com)"
            PivaNlpVertical.DESIGN_CREATIVE ->
                "$topic (site:nngroup.com OR site:smashingmagazine.com OR site:archdaily.com OR site:dezeen.com OR site:figma.com)"
            PivaNlpVertical.AUTOMOTIVE_VEHICLES ->
                "$topic (site:caranddriver.com OR site:motortrend.com OR site:edmunds.com OR site:kbb.com OR site:topgear.com)"
            PivaNlpVertical.GAMING_ESPORTS ->
                "$topic (site:ign.com OR site:pcgamer.com OR site:gamespot.com OR site:eurogamer.net OR site:metacritic.com)"
            PivaNlpVertical.REAL_ESTATE_HOME ->
                "$topic (site:zillow.com OR site:realtor.com OR site:thespruce.com OR site:thisoldhouse.com OR site:houzz.com)"
            PivaNlpVertical.CAREER_BUSINESS ->
                "$topic (site:hbr.org OR site:linkedin.com OR site:forbes.com OR site:glassdoor.com OR site:mckinsey.com)"
            PivaNlpVertical.SPORTS_LIVE ->
                "$topic (site:espncricinfo.com OR site:crictracker.com OR site:espn.com OR site:skysports.com OR site:bbc.com)"
            PivaNlpVertical.SHOPPING_PRODUCTS -> when (effectiveRegion) {
                SearchRegionFilter.NEPAL -> "$topic (site:daraz.com.np OR site:hamrobazaar.com OR site:amazon.com OR site:alibaba.com)"
                SearchRegionFilter.INDIA -> "$topic (site:amazon.in OR site:flipkart.com OR site:alibaba.com)"
                else -> "$topic (site:amazon.com OR site:alibaba.com OR site:ebay.com OR site:flipkart.com)"
            }
            PivaNlpVertical.ENCYCLOPEDIC_CIVICS -> when (effectiveRegion) {
                SearchRegionFilter.NEPAL -> "$topic (site:en.wikipedia.org OR site:britannica.com OR site:gov.np)"
                else -> "$topic (site:en.wikipedia.org OR site:britannica.com)"
            }
            PivaNlpVertical.COMMUNITY_QA ->
                "$topic (site:reddit.com OR site:youtube.com OR site:quora.com OR site:x.com OR site:threads.net)"
            PivaNlpVertical.NEWS_CURRENT -> when (effectiveRegion) {
                SearchRegionFilter.NEPAL -> "$topic (site:kathmandupost.com OR site:onlinekhabar.com OR site:bbc.com OR site:cnn.com)"
                SearchRegionFilter.USA -> "$topic (site:cnn.com OR site:cnbc.com OR site:abcnews.go.com OR site:reuters.com)"
                SearchRegionFilter.INDIA -> "$topic (site:aajtak.in OR site:moneycontrol.com OR site:livemint.com OR site:ndtv.com)"
                SearchRegionFilter.UK -> "$topic (site:bbc.co.uk OR site:bbc.com OR site:news.sky.com OR site:theguardian.com)"
                else -> "$topic (site:bbc.com OR site:cnn.com OR site:cnbc.com OR site:abcnews.go.com OR site:news.sky.com OR site:aajtak.in)"
            }
            else -> null
        }
    }

    private fun hostMatchesAny(host: String, domainSet: Set<String>): Boolean =
        domainSet.any { d -> host == d || host.endsWith(".$d") }

    private fun isDomainInMasterVertical(host: String, vertical: PivaNlpVertical): Boolean {
        val targetCats = mappedMasterDirectoryCategoryIds(vertical)
        if (targetCats.isEmpty()) return false
        val entry = PivaMasterDirectoryEngine.lookupByDomain(host) ?: return false
        return entry.categoryId in targetCats
    }

    /**
     * Vertical Authority & Strict Cross-Vertical Demotion Multiplier:
     * 1. Strongly elevates the true category leaders AND all 120-category Master Directory matches
     *    for the query's detected intent (Health -> Mayo Clinic/NIH/CDC/WHO/WebMD; Finance -> Investopedia/
     *    Bloomberg/Yahoo Finance/CFI/Reuters; Photography -> DPReview/PetaPixel/Photography Life; etc.).
     * 2. Heavily demotes Stack Overflow, GitHub, W3Schools, and coding Q&A (`0.18x`) whenever
     *    the user is searching non-coding topics like Health, Finance, Photography, Food, Travel, etc.
     */
    fun computeVerticalAuthorityMultiplier(
        analysis: PivaNlpQueryAnalysis,
        domain: String,
        sourceNode: String,
        tags: List<String>
    ): Double {
        val host = domain.trim().lowercase().removePrefix("www.").removePrefix("m.")
        val lowerSource = sourceNode.lowercase()
        val isWiki = host.endsWith("wikipedia.org")
        val isDevDomain = isDeveloperOnlyDomain(host, sourceNode)
        val allowDevNoise = shouldQueryCodingDeveloperNodes(analysis)

        // Hard off-vertical penalty: coding Q&A/repos must NEVER sit on top of Health, Finance, Photography, etc.
        if (isDevDomain && !allowDevNoise && analysis.vertical != PivaNlpVertical.GENERAL_WEB) {
            return 0.18
        }

        val masterAligned = isDomainInMasterVertical(host, analysis.vertical)

        return when (analysis.vertical) {
            PivaNlpVertical.CODING_TUTORIAL -> when {
                host == "w3schools.com" || host == "geeksforgeeks.org" -> 1.48
                host == "tutorialspoint.com" || host == "stackoverflow.com" || host == "developer.mozilla.org" || host == "freecodecamp.org" -> 1.42
                hostMatchesAny(host, CODING_AUTHORITY_DOMAINS) || lowerSource.contains("stackoverflow") -> 1.32
                masterAligned -> 1.24
                isWiki -> 0.76
                else -> 1.0
            }
            PivaNlpVertical.ENCYCLOPEDIC_CIVICS -> when {
                host == "en.wikipedia.org" || host == "wikipedia.org" -> 1.42
                host == "britannica.com" -> 1.38
                host.endsWith(".gov") || host.endsWith(".gov.np") || host.endsWith(".edu") -> 1.34
                hostMatchesAny(host, ENCYCLOPEDIC_AUTHORITY_DOMAINS) || masterAligned -> 1.28
                else -> 1.0
            }
            PivaNlpVertical.FINANCE_INVESTING -> when {
                host == "investopedia.com" -> 1.72
                host == "britannica.com" || host == "corporatefinanceinstitute.com" || host == "investing.com" || host == "consumerfinance.gov" -> 1.56
                host == "bloomberg.com" || host == "finance.yahoo.com" || host == "reuters.com" ||
                    host == "cnbc.com" || host == "morningstar.com" || host == "nerdwallet.com" ||
                    host == "bankrate.com" || host == "moneycontrol.com" || host == "livemint.com" ||
                    host == "nasdaq.com" || host == "sharesansar.com" || host == "merolagani.com" -> 1.48
                hostMatchesAny(host, FINANCE_AUTHORITY_DOMAINS) || masterAligned -> 1.38
                isWiki -> 1.08
                else -> 0.92
            }
            PivaNlpVertical.HEALTH_MEDICAL -> when {
                host == "mayoclinic.org" -> 1.74
                host == "medlineplus.gov" || host == "nih.gov" || host == "ncbi.nlm.nih.gov" ||
                    host == "pubmed.ncbi.nlm.nih.gov" || host == "pmc.ncbi.nlm.nih.gov" ||
                    host == "europepmc.org" || lowerSource.contains("medlineplus") || lowerSource.contains("pubmed") -> 1.66
                host == "clevelandclinic.org" || host == "my.clevelandclinic.org" || host == "who.int" ||
                    host == "cdc.gov" || host == "hopkinsmedicine.org" || host == "cancer.org" ||
                    host == "cancer.gov" || host == "nhs.uk" -> 1.58
                host == "webmd.com" || host == "healthline.com" || host == "health.harvard.edu" ||
                    host == "medicalnewstoday.com" || hostMatchesAny(host, HEALTH_AUTHORITY_DOMAINS) -> 1.48
                masterAligned -> 1.40
                isWiki -> 0.78
                else -> 0.88
            }
            PivaNlpVertical.PHOTOGRAPHY_ARTS -> when {
                host == "dpreview.com" || host == "petapixel.com" || host == "photographylife.com" -> 1.64
                host == "fstoppers.com" || host == "digitalcameraworld.com" || host == "bhphotovideo.com" || host == "dxomark.com" -> 1.52
                hostMatchesAny(host, PHOTOGRAPHY_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.82
                else -> 0.94
            }
            PivaNlpVertical.FOOD_COOKING -> when {
                host == "seriouseats.com" || host == "allrecipes.com" || host == "bonappetit.com" || host == "bbcgoodfood.com" -> 1.60
                hostMatchesAny(host, FOOD_COOKING_AUTHORITY_DOMAINS) || masterAligned -> 1.42
                isWiki -> 0.80
                else -> 0.94
            }
            PivaNlpVertical.TRAVEL_PLACES -> when {
                host == "lonelyplanet.com" || host == "tripadvisor.com" || host == "en.wikivoyage.org" -> 1.56
                hostMatchesAny(host, TRAVEL_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.92
                else -> 0.94
            }
            PivaNlpVertical.SCIENCE_SPACE -> when {
                host == "nasa.gov" || host == "nature.com" || host == "science.org" || host == "quantamagazine.org" -> 1.58
                hostMatchesAny(host, SCIENCE_SPACE_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.94
                else -> 0.94
            }
            PivaNlpVertical.LAW_LEGAL -> when {
                host == "law.cornell.edu" || host == "justia.com" || host == "supremecourt.gov" ||
                    host == "lawcommission.gov.np" || host == "supremecourt.gov.np" -> 1.60
                hostMatchesAny(host, LAW_LEGAL_AUTHORITY_DOMAINS) || host.endsWith(".gov") || host.endsWith(".gov.np") || masterAligned -> 1.42
                isWiki -> 0.88
                else -> 0.94
            }
            PivaNlpVertical.EDUCATION_LEARNING -> when {
                host == "khanacademy.org" || host == "britannica.com" || host == "ocw.mit.edu" || host == "coursera.org" -> 1.54
                hostMatchesAny(host, EDUCATION_AUTHORITY_DOMAINS) || host.endsWith(".edu") || masterAligned -> 1.38
                else -> 0.95
            }
            PivaNlpVertical.ENTERTAINMENT_MEDIA -> when {
                host == "imdb.com" || host == "rottentomatoes.com" || host == "letterboxd.com" || host == "goodreads.com" -> 1.58
                hostMatchesAny(host, ENTERTAINMENT_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.88
                else -> 0.94
            }
            PivaNlpVertical.DESIGN_CREATIVE -> when {
                host == "nngroup.com" || host == "smashingmagazine.com" || host == "archdaily.com" || host == "dezeen.com" -> 1.56
                hostMatchesAny(host, DESIGN_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.82
                else -> 0.94
            }
            PivaNlpVertical.AUTOMOTIVE_VEHICLES -> when {
                host == "caranddriver.com" || host == "motortrend.com" || host == "edmunds.com" || host == "kbb.com" -> 1.56
                hostMatchesAny(host, AUTOMOTIVE_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.82
                else -> 0.94
            }
            PivaNlpVertical.GAMING_ESPORTS -> when {
                host == "ign.com" || host == "pcgamer.com" || host == "gamespot.com" || host == "metacritic.com" -> 1.56
                hostMatchesAny(host, GAMING_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.84
                else -> 0.94
            }
            PivaNlpVertical.REAL_ESTATE_HOME -> when {
                host == "zillow.com" || host == "realtor.com" || host == "thespruce.com" || host == "thisoldhouse.com" -> 1.56
                hostMatchesAny(host, REAL_ESTATE_AUTHORITY_DOMAINS) || masterAligned -> 1.40
                isWiki -> 0.82
                else -> 0.94
            }
            PivaNlpVertical.CAREER_BUSINESS -> when {
                host == "hbr.org" || host == "linkedin.com" || host == "forbes.com" || host == "glassdoor.com" -> 1.54
                hostMatchesAny(host, CAREER_BUSINESS_AUTHORITY_DOMAINS) || masterAligned -> 1.38
                isWiki -> 0.84
                else -> 0.94
            }
            PivaNlpVertical.SPORTS_LIVE -> when {
                host == "espncricinfo.com" || host == "crictracker.com" || host == "espn.com" -> 1.54
                host == "cricbuzz.com" || host == "bbc.com" || host == "bbc.co.uk" || host == "skysports.com" || host == "news.sky.com" -> 1.42
                hostMatchesAny(host, SPORTS_AUTHORITY_DOMAINS) || masterAligned -> 1.34
                isWiki -> 0.78
                else -> 0.92
            }
            PivaNlpVertical.SHOPPING_PRODUCTS -> when {
                host == "amazon.com" || host == "amazon.in" || host == "alibaba.com" -> 1.52
                host == "flipkart.com" || host == "daraz.com.np" || host == "daraz.pk" || host == "hamrobazaar.com" -> 1.46
                hostMatchesAny(host, SHOPPING_AUTHORITY_DOMAINS) || masterAligned -> 1.36
                isWiki -> 0.72
                else -> 0.94
            }
            PivaNlpVertical.COMMUNITY_QA -> when {
                host == "reddit.com" || host == "old.reddit.com" || lowerSource.contains("reddit") -> 1.44
                host == "youtube.com" || host == "tiktok.com" || host == "x.com" || host == "threads.net" || host == "facebook.com" -> 1.38
                host == "quora.com" || hostMatchesAny(host, COMMUNITY_SOCIAL_DOMAINS) -> 1.26
                else -> 1.0
            }
            PivaNlpVertical.NEWS_CURRENT -> when {
                host == "bbc.com" || host == "bbc.co.uk" || host == "cnn.com" || host == "cnbc.com" ||
                    host == "abcnews.go.com" || host == "news.sky.com" || host == "aajtak.in" ||
                    host == "moneycontrol.com" || host == "livemint.com" || host == "reuters.com" || host == "apnews.com" -> 1.48
                hostMatchesAny(host, NEWS_AUTHORITY_DOMAINS) || lowerSource.contains("news") || tags.any { it.equals("News", true) } || masterAligned -> 1.34
                isWiki -> 0.76
                else -> 0.94
            }
            PivaNlpVertical.WEATHER_LIVE -> if (masterAligned) 1.35 else 1.0
            PivaNlpVertical.GENERAL_WEB -> if (isDevDomain && !allowDevNoise) 0.55 else 1.0
        }
    }

    /**
     * Strict Geo & Market Disambiguation Multiplier:
     * Prevents cross-country pollution (e.g., never showing NEPSE or Indian news when the user
     * searches for NASDAQ or America today news; boosts Nepal portals when searching from/for Nepal).
     */
    fun computeGeoAndMarketMultiplier(
        analysis: PivaNlpQueryAnalysis,
        domain: String,
        title: String,
        snippet: String
    ): Double {
        val region = analysis.effectiveRegion
        if (region == SearchRegionFilter.GLOBAL) return 1.0

        val host = domain.trim().lowercase().removePrefix("www.").removePrefix("m.")
        val combined = "$host ${title.lowercase()} ${snippet.lowercase()}"

        val isNepalSource = host.endsWith(".np") || host in NEPAL_DOMAINS ||
            combined.contains("nepse") || combined.contains("nepal stock exchange") ||
            combined.contains("kathmandu post") || combined.contains("onlinekhabar")
        val isIndiaSource = host.endsWith(".in") || host in INDIA_DOMAINS ||
            combined.contains("sensex") || combined.contains("nifty 50") || combined.contains("dalal street")
        val isUsaSource = host in USA_DOMAINS || host.endsWith(".gov") ||
            combined.contains("nasdaq") || combined.contains("wall street") || combined.contains("united states")
        val isUkSource = host.endsWith(".uk") || host in UK_DOMAINS

        val isRegionalVertical = analysis.vertical == PivaNlpVertical.NEWS_CURRENT ||
            analysis.vertical == PivaNlpVertical.FINANCE_INVESTING ||
            analysis.vertical == PivaNlpVertical.WEATHER_LIVE ||
            analysis.isExplicitGeoQuery

        return when (region) {
            SearchRegionFilter.USA -> when {
                isNepalSource || isIndiaSource -> if (isRegionalVertical) 0.22 else 0.58
                isUsaSource -> 1.32
                else -> 1.0
            }
            SearchRegionFilter.NEPAL -> when {
                isNepalSource -> 1.38
                (isIndiaSource && (analysis.vertical == PivaNlpVertical.NEWS_CURRENT || analysis.vertical == PivaNlpVertical.FINANCE_INVESTING)) -> 0.55
                else -> 1.0
            }
            SearchRegionFilter.INDIA -> when {
                isIndiaSource -> 1.36
                isNepalSource && isRegionalVertical -> 0.35
                else -> 1.0
            }
            SearchRegionFilter.UK -> when {
                isUkSource -> 1.35
                (isNepalSource || isIndiaSource) && isRegionalVertical -> 0.30
                else -> 1.0
            }
            SearchRegionFilter.JAPAN -> when {
                host.endsWith(".jp") || combined.contains("japan") || combined.contains("tokyo") || combined.contains("nikkei") -> 1.35
                (isNepalSource || isIndiaSource) && isRegionalVertical -> 0.35
                else -> 1.0
            }
            SearchRegionFilter.EUROPE -> when {
                host.endsWith(".eu") || host.endsWith(".de") || host.endsWith(".fr") || combined.contains("europe") -> 1.30
                (isNepalSource || isIndiaSource) && isRegionalVertical -> 0.35
                else -> 1.0
            }
            SearchRegionFilter.GLOBAL -> 1.0
        }
    }
}
