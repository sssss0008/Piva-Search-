package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Expansion Pack adding 35+ flagship competitor tools (Dev/SEO/Data, 118-Element Periodic Table,
 * Physics/Astronomy/Display/Date calculators, Finance/FIRE/Mortgage/Crypto DCA, and 7 extra !Bangs),
 * expanding Piva Power Suite to 160+ real executable features.
 */
object PivaPowerSuiteExpansionPack {

    val extraFeatures: List<PowerFeatureSpec> = listOf(
        // ==================== 10 NEW DEV, SEO & DATA TOOLS ====================
        PowerFeatureSpec("dev_jwt_inspector", "JWT Token Decoder & Inspector", PowerFeatureCategory.DEV_CRYPTO, "Decode JWT header & payload claims locally without sending tokens online", "Paste JWT (header.payload.sig)", "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiJwaXZhX3VzZXIiLCJuYW1lIjoiUGl2YSBTZWFyY2giLCJyb2xlIjoiYWRtaW4ifQ.signature"),
        PowerFeatureSpec("dev_regex_live", "Live Regex Pattern Tester", PowerFeatureCategory.DEV_CRYPTO, "Test regular expressions against sample text (pattern|text)", "regex_pattern|sample_text", "\\b[A-Z][a-z]+\\b|Piva Search Engine beats Competitors in 2026"),
        PowerFeatureSpec("dev_csv_json", "CSV to JSON Converter", PowerFeatureCategory.DEV_CRYPTO, "Convert comma-separated rows into structured JSON array", "header1,header2;val1,val2", "name,country,score;Piva,Nepal,99;Brave,USA,88;Kagi,USA,91"),
        PowerFeatureSpec("dev_sql_fmt", "SQL Query Pretty Formatter", PowerFeatureCategory.DEV_CRYPTO, "Format and uppercase SQL clauses cleanly for readability", "Raw SQL query", "select id, title, rank_score from crawled_pages where trust_score > 80 order by rank_score desc limit 20"),
        PowerFeatureSpec("dev_semver_cmp", "SemVer Version Comparator", PowerFeatureCategory.DEV_CRYPTO, "Compare two semantic versions (v1 vs v2) and detect major/minor/patch bumps", "versionA|versionB", "2.14.3|3.0.0"),
        PowerFeatureSpec("dev_og_meta_gen", "SEO OpenGraph & Twitter Meta Generator", PowerFeatureCategory.TEXT_SEO, "Generate complete HTML <meta> tags for SEO, OpenGraph & X cards", "Title|Description|URL|ImageURL", "Piva Search|Private AI Search Engine & Browser|https://piva.search|https://piva.search/og.png"),
        PowerFeatureSpec("dev_jsonld_gen", "Schema.org JSON-LD Builder", PowerFeatureCategory.TEXT_SEO, "Generate valid Google Rich Snippet JSON-LD Article/WebSite markup", "Type|Headline|Author|URL", "Article|How BM25 & PageRank Work|Piva Research|https://piva.search/bm25"),
        PowerFeatureSpec("dev_dork_builder", "Advanced Search Operator / Dork Builder", PowerFeatureCategory.PRIVACY_NET, "Compose precision Google/Piva queries (site|filetype|intitle|keyword)", "site|filetype|intitle|keyword", "gov.np|pdf|annual report|renewable energy"),
        PowerFeatureSpec("dev_mime_lookup", "File Extension & MIME Type Lookup", PowerFeatureCategory.DEV_CRYPTO, "Lookup standard IANA MIME content types & charset info by extension", "Extension (e.g. pdf, json, webp)", "webp"),
        PowerFeatureSpec("dev_git_recipe", "Git Command Recipe Generator", PowerFeatureCategory.DEV_CRYPTO, "Instant copy-ready Git workflows (undo, rebase, stash, tag, bisect, clean)", "Task keyword (undo/rebase/stash/branch/tag)", "undo"),

        // ==================== 10 NEW SCIENCE, PHYSICS, CHEMISTRY & TIME TOOLS ====================
        PowerFeatureSpec("sci_periodic", "Periodic Table (All 118 Elements)", PowerFeatureCategory.MATH_SCIENCE, "Lookup atomic number, symbol, mass, group & category for all 118 elements", "Symbol, name, or atomic # (e.g. Au, 79, Carbon)", "Au"),
        PowerFeatureSpec("sci_ideal_gas", "Ideal Gas Law (PV = nRT)", PowerFeatureCategory.MATH_SCIENCE, "Compute pressure, volume, moles, or temperature (n_moles, T_kelvin, V_liters)", "moles, temp_K, vol_L", "2, 298.15, 24.47"),
        PowerFeatureSpec("sci_projectile", "Projectile Motion Physics Calculator", PowerFeatureCategory.MATH_SCIENCE, "Calculate range, max height & flight time (velocity m/s, angle deg)", "velocity_m_s, angle_deg", "45, 45"),
        PowerFeatureSpec("sci_mech_energy", "Kinetic & Potential Energy Calculator", PowerFeatureCategory.MATH_SCIENCE, "Compute KE = ½mv² and PE = mgh (mass kg, velocity m/s, height m)", "mass_kg, velocity_ms, height_m", "75, 10, 20"),
        PowerFeatureSpec("sci_decibel", "Decibel (dB) Sound & Power Ratio", PowerFeatureCategory.MATH_SCIENCE, "Convert power/amplitude ratio to dB and human loudness perception", "power_ratio (e.g. 100)", "100"),
        PowerFeatureSpec("sci_astro_dist", "Astronomy Distance Converter (AU/LY/pc)", PowerFeatureCategory.CONVERTERS_HEALTH, "Convert Light-Years, Parsecs, AU & billion km", "Value & unit (e.g. 4.24 ly or 1 au)", "4.24 ly"),
        PowerFeatureSpec("sci_battery_solar", "Battery Charge & Solar Power Estimator", PowerFeatureCategory.CONVERTERS_HEALTH, "Estimate charging hours & daily solar kWh (mAh, Volts, Watts)", "capacity_mAh, voltage_V, charger_W", "5000, 3.85, 30"),
        PowerFeatureSpec("sci_screen_ppi", "Screen PPI / DPI & Aspect Ratio", PowerFeatureCategory.CONVERTERS_HEALTH, "Calculate display pixel density (PPI), dot pitch & ratio (W, H, inches)", "width_px, height_px, diag_inches", "2400, 1080, 6.5"),
        PowerFeatureSpec("sci_age_days", "Exact Age & Days Between Dates", PowerFeatureCategory.CONVERTERS_HEALTH, "Compute exact years, months, days & weekday from YYYY-MM-DD", "YYYY-MM-DD (or two dates separated by |)", "2000-01-01"),
        PowerFeatureSpec("sci_meeting_overlap", "Global Timezone Overlap Finder", PowerFeatureCategory.CONVERTERS_HEALTH, "Find best overlapping working hours between Kathmandu, London, NYC & Tokyo", "Base hour UTC (0-23) or 'best'", "best"),

        // ==================== 8 NEW FINANCE, FIRE, MORTGAGE & CRYPTO TOOLS ====================
        PowerFeatureSpec("fin_mortgage_amort", "Home Mortgage & Amortization Breakdown", PowerFeatureCategory.FINANCE, "Full monthly P&I, total interest & Year-1 principal vs interest split", "home_price, down_pct, rate_pct, years", "450000, 20, 6.5, 30"),
        PowerFeatureSpec("fin_inflation", "Inflation & Purchasing Power Calculator", PowerFeatureCategory.FINANCE, "Compute future equivalent cost & purchasing power erosion (amount, rate%, yrs)", "amount, inflation_pct, years", "10000, 5.5, 10"),
        PowerFeatureSpec("fin_fire_calc", "FIRE Financial Independence Calculator", PowerFeatureCategory.FINANCE, "Calculate 4%-Rule FIRE number & years to retire (annual_spend, current_saved, annual_save)", "annual_spend, saved, annual_save", "36000, 120000, 24000"),
        PowerFeatureSpec("fin_emergency", "Emergency Fund Runway Calculator", PowerFeatureCategory.FINANCE, "Compute 6-month & 12-month safety targets & runway (monthly_expenses, cash_saved)", "monthly_expenses, cash_saved", "1800, 9500"),
        PowerFeatureSpec("fin_crypto_dca", "Crypto / Stock DCA & P/L Calculator", PowerFeatureCategory.FINANCE, "Compute average entry price, unrealized profit/loss & ROI (invested, buy_price, current_price)", "invested_usd, buy_price, current_price", "2500, 42000, 96000"),
        PowerFeatureSpec("fin_freelance_rate", "Freelance Target Hourly Rate Calculator", PowerFeatureCategory.FINANCE, "Reverse-engineer minimum billable hourly rate (target_annual, billable_hrs_wk, tax_pct)", "target_annual, hrs_per_wk, tax_pct", "90000, 28, 25"),
        PowerFeatureSpec("fin_markup_margin", "Profit Markup vs Gross Margin Calculator", PowerFeatureCategory.FINANCE, "Calculate selling price, profit, margin% & markup% (cost, sell_price)", "cost, selling_price", "60, 100"),
        PowerFeatureSpec("fin_dividend", "Dividend Yield & Passive Income Estimator", PowerFeatureCategory.FINANCE, "Project annual, monthly & DRIP 10-year dividend income (portfolio, yield_pct)", "portfolio_value, yield_pct", "100000, 4.2"),

        // ==================== 7 NEW EXTENDED !BANG SEARCH ENGINES ====================
        PowerFeatureSpec("bang_perplexity", "!pplx Perplexity AI", PowerFeatureCategory.SEARCH_BANGS, "Launch query directly on Perplexity AI answer engine", "Research question", "state of open source web crawlers 2026", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!pplx", "perplexity.ai"),
        PowerFeatureSpec("bang_hf", "!hf Hugging Face Models", PowerFeatureCategory.SEARCH_BANGS, "Search open-source AI models, datasets & Spaces on Hugging Face", "Model or dataset", "deepseek r1", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!hf", "huggingface.co"),
        PowerFeatureSpec("bang_kaggle", "!kg Kaggle Datasets & ML", PowerFeatureCategory.SEARCH_BANGS, "Search machine learning datasets & notebooks on Kaggle", "Dataset topic", "nepal tourism statistics", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!kg", "kaggle.com"),
        PowerFeatureSpec("bang_hackernews", "!hn Hacker News Search", PowerFeatureCategory.SEARCH_BANGS, "Search startup, AI & systems discussions via Algolia HN", "Tech topic", "search engine architecture", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!hn", "hn.algolia.com"),
        PowerFeatureSpec("bang_caniuse", "!ciu Can I Use Web APIs", PowerFeatureCategory.SEARCH_BANGS, "Check browser compatibility tables for CSS/HTML/JS features", "Web feature", "container queries", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!ciu", "caniuse.com"),
        PowerFeatureSpec("bang_imdb", "!imdb IMDb Movies & TV", PowerFeatureCategory.SEARCH_BANGS, "Search films, cast, ratings & reviews on IMDb", "Movie or actor", "Interstellar", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!imdb", "imdb.com"),
        PowerFeatureSpec("bang_maps_g", "!gmaps Google Maps Live", PowerFeatureCategory.SEARCH_BANGS, "Open live directions & places on Google Maps", "Place or address", "Kathmandu Durbar Square", PowerFeatureActionType.OPEN_LIVE_SEARCH_URL, "!gmaps", "maps.google.com")
    )

    val extraBangTemplates: Map<String, Pair<String, String>> = mapOf(
        "!pplx" to ("Perplexity AI" to "https://www.perplexity.ai/search?q={q}"),
        "!hf" to ("Hugging Face" to "https://huggingface.co/models?search={q}"),
        "!kg" to ("Kaggle" to "https://www.kaggle.com/search?q={q}"),
        "!hn" to ("Hacker News" to "https://hn.algolia.com/?q={q}"),
        "!ciu" to ("Can I Use" to "https://caniuse.com/?search={q}"),
        "!imdb" to ("IMDb" to "https://www.imdb.com/find/?q={q}"),
        "!gmaps" to ("Google Maps" to "https://www.google.com/maps/search/?api=1&query={q}")
    )

    fun executeExtraFeature(featureId: String, input: String): PowerToolExecutionResult? {
        return when (featureId) {
            "dev_jwt_inspector" -> decodeJwt(input)
            "dev_regex_live" -> runRegexTester(input)
            "dev_csv_json" -> convertCsvToJson(input)
            "dev_sql_fmt" -> formatSql(input)
            "dev_semver_cmp" -> compareSemVer(input)
            "dev_og_meta_gen" -> generateOgMetaTags(input)
            "dev_jsonld_gen" -> generateJsonLd(input)
            "dev_dork_builder" -> buildSearchDork(input)
            "dev_mime_lookup" -> lookupMimeType(input)
            "dev_git_recipe" -> generateGitRecipe(input)

            "sci_periodic" -> lookupPeriodicElement(input)
            "sci_ideal_gas" -> computeIdealGas(input)
            "sci_projectile" -> computeProjectile(input)
            "sci_mech_energy" -> computeMechEnergy(input)
            "sci_decibel" -> computeDecibel(input)
            "sci_astro_dist" -> convertAstroDistance(input)
            "sci_battery_solar" -> computeBatterySolar(input)
            "sci_screen_ppi" -> computeScreenPpi(input)
            "sci_age_days" -> computeAgeAndDays(input)
            "sci_meeting_overlap" -> findMeetingOverlap(input)

            "fin_mortgage_amort" -> computeMortgageAmort(input)
            "fin_inflation" -> computeInflation(input)
            "fin_fire_calc" -> computeFireNumber(input)
            "fin_emergency" -> computeEmergencyRunway(input)
            "fin_crypto_dca" -> computeCryptoDca(input)
            "fin_freelance_rate" -> computeFreelanceRate(input)
            "fin_markup_margin" -> computeMarkupMargin(input)
            "fin_dividend" -> computeDividendYield(input)
            else -> null
        }
    }

    // ==================== DEV & SEO IMPLEMENTATIONS ====================

    private fun decodeJwt(token: String): PowerToolExecutionResult {
        val parts = token.trim().split(".")
        if (parts.size < 2) {
            return PowerToolExecutionResult("JWT Decoder", "Invalid JWT format", "Expected 3 dot-separated Base64URL parts: header.payload.signature")
        }
        val header = String(decodeBase64UrlPure(parts[0]), Charsets.UTF_8)
        val payload = String(decodeBase64UrlPure(parts[1]), Charsets.UTF_8)
        val sigStatus = if (parts.size >= 3 && parts[2].isNotBlank()) "Present (${parts[2].length} chars)" else "Unsigned (none)"
        return PowerToolExecutionResult(
            "Decoded JWT Claims (100% Local)",
            "Payload: $payload",
            "Header: $header\nSignature: $sigStatus"
        )
    }

    private fun runRegexTester(input: String): PowerToolExecutionResult {
        val idx = input.indexOf('|')
        val pattern = if (idx > 0) input.substring(0, idx).trim() else input.trim()
        val sample = if (idx > 0) input.substring(idx + 1).trim() else "Piva Search 2026"
        val regex = Regex(pattern)
        val matches = regex.findAll(sample).mapIndexed { i, m -> "#${i + 1}: \"${m.value}\" [${m.range.first}..${m.range.last}]" }.toList()
        return PowerToolExecutionResult(
            "Regex Match Results",
            if (matches.isEmpty()) "0 matches found" else "${matches.size} match(es): ${matches.take(8).joinToString(" • ")}",
            "Pattern: /$pattern/ • Full string match: ${regex.matches(sample)}"
        )
    }

    private fun convertCsvToJson(input: String): PowerToolExecutionResult {
        val rows = input.split(Regex("[;\\n]+")).map { it.trim() }.filter { it.isNotBlank() }
            .map { line -> line.split(",").map { it.trim() } }
        if (rows.size < 2) {
            return PowerToolExecutionResult("CSV to JSON", "[]", "Provide a header row + at least 1 data row separated by ; or newlines")
        }
        val headers = rows.first()
        val jsonRows = rows.drop(1).map { row ->
            val fields = headers.mapIndexed { i, h ->
                val v = row.getOrElse(i) { "" }
                val encodedVal = if (v.toDoubleOrNull() != null || v == "true" || v == "false") v else "\"${v.replace("\"", "\\\"")}\""
                "\"$h\": $encodedVal"
            }
            "  { ${fields.joinToString(", ")} }"
        }
        val out = "[\n${jsonRows.joinToString(",\n")}\n]"
        return PowerToolExecutionResult("CSV → JSON (${rows.size - 1} objects)", out, "Columns: ${headers.joinToString(", ")}")
    }

    private fun formatSql(raw: String): PowerToolExecutionResult {
        val keywords = listOf("SELECT", "FROM", "WHERE", "INNER JOIN", "LEFT JOIN", "RIGHT JOIN", "JOIN", "GROUP BY", "ORDER BY", "HAVING", "LIMIT", "OFFSET", "INSERT INTO", "VALUES", "UPDATE", "SET", "DELETE FROM", "AND", "OR")
        var formatted = raw.trim().replace(Regex("\\s+"), " ")
        for (kw in keywords) {
            val regex = Regex("\\b${kw.replace(" ", "\\s+")}\\b", RegexOption.IGNORE_CASE)
            formatted = regex.replace(formatted) {
                if (kw in listOf("AND", "OR")) "\n  $kw" else "\n$kw"
            }
        }
        formatted = formatted.trim()
        return PowerToolExecutionResult("Formatted SQL", formatted, "Normalized ${keywords.size} standard SQL clauses")
    }

    private fun compareSemVer(input: String): PowerToolExecutionResult {
        val parts = input.split("|", " vs ", " ").map { it.trim().removePrefix("v") }.filter { it.contains(".") }
        val v1 = parts.getOrElse(0) { "1.0.0" }.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val v2 = parts.getOrElse(1) { "2.0.0" }.split(".").map { it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0 }
        val a = Triple(v1.getOrElse(0) { 0 }, v1.getOrElse(1) { 0 }, v1.getOrElse(2) { 0 })
        val b = Triple(v2.getOrElse(0) { 0 }, v2.getOrElse(1) { 0 }, v2.getOrElse(2) { 0 })
        val cmp = compareValuesBy(a, b, { it.first }, { it.second }, { it.third })
        val verdict = when {
            cmp < 0 -> "${parts.getOrElse(0) { "1.0.0" }} < ${parts.getOrElse(1) { "2.0.0" }} (Upgrade Available)"
            cmp > 0 -> "${parts.getOrElse(0) { "1.0.0" }} > ${parts.getOrElse(1) { "2.0.0" }} (Newer)"
            else -> "Exact Same Version"
        }
        val bump = when {
            a.first != b.first -> "MAJOR (Breaking changes possible)"
            a.second != b.second -> "MINOR (Backward-compatible features)"
            a.third != b.third -> "PATCH (Bug fixes)"
            else -> "No change"
        }
        return PowerToolExecutionResult("SemVer Comparison", verdict, "Change type: $bump")
    }

    private fun generateOgMetaTags(input: String): PowerToolExecutionResult {
        val p = input.split("|").map { it.trim() }
        val title = p.getOrElse(0) { "Piva Search" }
        val desc = p.getOrElse(1) { "Privacy-first AI Search Engine" }
        val url = p.getOrElse(2) { "https://piva.search" }
        val img = p.getOrElse(3) { "https://piva.search/og.png" }
        val html = """
            <meta name="description" content="$desc" />
            <meta property="og:type" content="website" />
            <meta property="og:title" content="$title" />
            <meta property="og:description" content="$desc" />
            <meta property="og:url" content="$url" />
            <meta property="og:image" content="$img" />
            <meta name="twitter:card" content="summary_large_image" />
            <meta name="twitter:title" content="$title" />
        """.trimIndent()
        return PowerToolExecutionResult("SEO / OpenGraph HTML Tags", html, "Ready to paste inside <head> for rich previews")
    }

    private fun generateJsonLd(input: String): PowerToolExecutionResult {
        val p = input.split("|").map { it.trim() }
        val type = p.getOrElse(0) { "Article" }
        val headline = p.getOrElse(1) { "Modern Search Architecture" }
        val author = p.getOrElse(2) { "Piva Research" }
        val url = p.getOrElse(3) { "https://piva.search" }
        val jsonLd = """
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "$type",
              "headline": "$headline",
              "author": { "@type": "Person", "name": "$author" },
              "url": "$url"
            }
            </script>
        """.trimIndent()
        return PowerToolExecutionResult("Schema.org JSON-LD ($type)", jsonLd, "Structured data for Rich Search Results & Knowledge Graph")
    }

    private fun buildSearchDork(input: String): PowerToolExecutionResult {
        val p = input.split("|").map { it.trim() }
        val site = p.getOrElse(0) { "gov.np" }
        val ft = p.getOrElse(1) { "pdf" }
        val intitle = p.getOrElse(2) { "report" }
        val kw = p.getOrElse(3) { "energy" }
        val query = buildList {
            if (site.isNotBlank()) add("site:$site")
            if (ft.isNotBlank()) add("filetype:$ft")
            if (intitle.isNotBlank()) add("intitle:\"$intitle\"")
            if (kw.isNotBlank()) add(kw)
        }.joinToString(" ")
        return PowerToolExecutionResult("Composed Search Operator Query", query, "Copy & paste directly into Piva Search, Google, or Bing")
    }

    private fun lookupMimeType(input: String): PowerToolExecutionResult {
        val ext = input.trim().lowercase(Locale.US).removePrefix(".")
        val map = mapOf(
            "html" to "text/html; charset=utf-8", "htm" to "text/html", "css" to "text/css",
            "js" to "application/javascript", "mjs" to "text/javascript", "json" to "application/json",
            "xml" to "application/xml", "pdf" to "application/pdf", "csv" to "text/csv",
            "txt" to "text/plain", "md" to "text/markdown", "png" to "image/png",
            "jpg" to "image/jpeg", "jpeg" to "image/jpeg", "webp" to "image/webp", "avif" to "image/avif",
            "svg" to "image/svg+xml", "gif" to "image/gif", "ico" to "image/x-icon",
            "mp4" to "video/mp4", "webm" to "video/webm", "mp3" to "audio/mpeg", "wav" to "audio/wav",
            "zip" to "application/zip", "gz" to "application/gzip", "tar" to "application/x-tar",
            "wasm" to "application/wasm", "apk" to "application/vnd.android.package-archive",
            "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
        val mime = map[ext] ?: "application/octet-stream (Generic binary for .$ext)"
        return PowerToolExecutionResult("MIME Type for .$ext", mime, "IANA Standard Content-Type Header")
    }

    private fun generateGitRecipe(input: String): PowerToolExecutionResult {
        val q = input.trim().lowercase(Locale.US)
        val (title, cmd, desc) = when {
            q.contains("undo") || q.contains("reset") -> Triple(
                "Undo Last Commit (Keep Changes)",
                "git reset --soft HEAD~1",
                "Moves HEAD back 1 commit while preserving all staged edits safely."
            )
            q.contains("stash") -> Triple(
                "Stash & Re-Apply Work",
                "git stash push -u -m \"wip\"\ngit stash pop",
                "Saves tracked + untracked files cleanly, then restores them later."
            )
            q.contains("rebase") -> Triple(
                "Interactive Squash / Rebase",
                "git fetch origin && git rebase -i origin/main",
                "Replays your branch cleanly onto the latest main commit."
            )
            q.contains("branch") -> Triple(
                "Create & Push Feature Branch",
                "git checkout -b feat/new-feature && git push -u origin HEAD",
                "Creates branch and sets upstream tracking automatically."
            )
            q.contains("tag") -> Triple(
                "Create Annotated Release Tag",
                "git tag -a v1.0.0 -m \"Release v1.0.0\" && git push origin v1.0.0",
                "Tags release commit and pushes tag to remote."
            )
            else -> Triple(
                "Inspect Pretty Commit Graph",
                "git log --oneline --graph --decorate --all -n 20",
                "Try keywords: undo, stash, rebase, branch, tag"
            )
        }
        return PowerToolExecutionResult(title, cmd, desc)
    }

    // ==================== SCIENCE & 118-ELEMENT PERIODIC TABLE ====================

    private val elements118: List<String> = listOf(
        "1|H|Hydrogen|1.008|Nonmetal", "2|He|Helium|4.0026|Noble Gas", "3|Li|Lithium|6.94|Alkali Metal",
        "4|Be|Beryllium|9.0122|Alkaline Earth", "5|B|Boron|10.81|Metalloid", "6|C|Carbon|12.011|Nonmetal",
        "7|N|Nitrogen|14.007|Nonmetal", "8|O|Oxygen|15.999|Nonmetal", "9|F|Fluorine|18.998|Halogen",
        "10|Ne|Neon|20.180|Noble Gas", "11|Na|Sodium|22.990|Alkali Metal", "12|Mg|Magnesium|24.305|Alkaline Earth",
        "13|Al|Aluminum|26.982|Post-Transition", "14|Si|Silicon|28.085|Metalloid", "15|P|Phosphorus|30.974|Nonmetal",
        "16|S|Sulfur|32.06|Nonmetal", "17|Cl|Chlorine|35.45|Halogen", "18|Ar|Argon|39.948|Noble Gas",
        "19|K|Potassium|39.098|Alkali Metal", "20|Ca|Calcium|40.078|Alkaline Earth", "21|Sc|Scandium|44.956|Transition Metal",
        "22|Ti|Titanium|47.867|Transition Metal", "23|V|Vanadium|50.942|Transition Metal", "24|Cr|Chromium|51.996|Transition Metal",
        "25|Mn|Manganese|54.938|Transition Metal", "26|Fe|Iron|55.845|Transition Metal", "27|Co|Cobalt|58.933|Transition Metal",
        "28|Ni|Nickel|58.693|Transition Metal", "29|Cu|Copper|63.546|Transition Metal", "30|Zn|Zinc|65.38|Transition Metal",
        "31|Ga|Gallium|69.723|Post-Transition", "32|Ge|Germanium|72.630|Metalloid", "33|As|Arsenic|74.922|Metalloid",
        "34|Se|Selenium|78.971|Nonmetal", "35|Br|Bromine|79.904|Halogen", "36|Kr|Krypton|83.798|Noble Gas",
        "37|Rb|Rubidium|85.468|Alkali Metal", "38|Sr|Strontium|87.62|Alkaline Earth", "39|Y|Yttrium|88.906|Transition Metal",
        "40|Zr|Zirconium|91.224|Transition Metal", "41|Nb|Niobium|92.906|Transition Metal", "42|Mo|Molybdenum|95.95|Transition Metal",
        "43|Tc|Technetium|98|Transition Metal", "44|Ru|Ruthenium|101.07|Transition Metal", "45|Rh|Rhodium|102.91|Transition Metal",
        "46|Pd|Palladium|106.42|Transition Metal", "47|Ag|Silver|107.87|Transition Metal", "48|Cd|Cadmium|112.41|Transition Metal",
        "49|In|Indium|114.82|Post-Transition", "50|Sn|Tin|118.71|Post-Transition", "51|Sb|Antimony|121.76|Metalloid",
        "52|Te|Tellurium|127.60|Metalloid", "53|I|Iodine|126.90|Halogen", "54|Xe|Xenon|131.29|Noble Gas",
        "55|Cs|Cesium|132.91|Alkali Metal", "56|Ba|Barium|137.33|Alkaline Earth", "57|La|Lanthanum|138.91|Lanthanide",
        "58|Ce|Cerium|140.12|Lanthanide", "59|Pr|Praseodymium|140.91|Lanthanide", "60|Nd|Neodymium|144.24|Lanthanide",
        "61|Pm|Promethium|145|Lanthanide", "62|Sm|Samarium|150.36|Lanthanide", "63|Eu|Europium|151.96|Lanthanide",
        "64|Gd|Gadolinium|157.25|Lanthanide", "65|Tb|Terbium|158.93|Lanthanide", "66|Dy|Dysprosium|162.50|Lanthanide",
        "67|Ho|Holmium|164.93|Lanthanide", "68|Er|Erbium|167.26|Lanthanide", "69|Tm|Thulium|168.93|Lanthanide",
        "70|Yb|Ytterbium|173.05|Lanthanide", "71|Lu|Lutetium|174.97|Lanthanide", "72|Hf|Hafnium|178.49|Transition Metal",
        "73|Ta|Tantalum|180.95|Transition Metal", "74|W|Tungsten|183.84|Transition Metal", "75|Re|Rhenium|186.21|Transition Metal",
        "76|Os|Osmium|190.23|Transition Metal", "77|Ir|Iridium|192.22|Transition Metal", "78|Pt|Platinum|195.08|Transition Metal",
        "79|Au|Gold|196.97|Transition Metal", "80|Hg|Mercury|200.59|Transition Metal", "81|Tl|Thallium|204.38|Post-Transition",
        "82|Pb|Lead|207.2|Post-Transition", "83|Bi|Bismuth|208.98|Post-Transition", "84|Po|Polonium|209|Post-Transition",
        "85|At|Astatine|210|Halogen", "86|Rn|Radon|222|Noble Gas", "87|Fr|Francium|223|Alkali Metal",
        "88|Ra|Radium|226|Alkaline Earth", "89|Ac|Actinium|227|Actinide", "90|Th|Thorium|232.04|Actinide",
        "91|Pa|Protactinium|231.04|Actinide", "92|U|Uranium|238.03|Actinide", "93|Np|Neptunium|237|Actinide",
        "94|Pu|Plutonium|244|Actinide", "95|Am|Americium|243|Actinide", "96|Cm|Curium|247|Actinide",
        "97|Bk|Berkelium|247|Actinide", "98|Cf|Californium|251|Actinide", "99|Es|Einsteinium|252|Actinide",
        "100|Fm|Fermium|257|Actinide", "101|Md|Mendelevium|258|Actinide", "102|No|Nobelium|259|Actinide",
        "103|Lr|Lawrencium|266|Actinide", "104|Rf|Rutherfordium|267|Transition Metal", "105|Db|Dubnium|268|Transition Metal",
        "106|Sg|Seaborgium|269|Transition Metal", "107|Bh|Bohrium|270|Transition Metal", "108|Hs|Hassium|277|Transition Metal",
        "109|Mt|Meitnerium|278|Unknown", "110|Ds|Darmstadtium|281|Unknown", "111|Rg|Roentgenium|282|Unknown",
        "112|Cn|Copernicium|285|Transition Metal", "113|Nh|Nihonium|286|Post-Transition", "114|Fl|Flerovium|289|Post-Transition",
        "115|Mc|Moscovium|290|Post-Transition", "116|Lv|Livermorium|293|Post-Transition", "117|Ts|Tennessine|294|Halogen",
        "118|Og|Oganesson|294|Noble Gas"
    )

    private fun lookupPeriodicElement(input: String): PowerToolExecutionResult {
        val q = input.trim().lowercase(Locale.US)
        val match = elements118.firstOrNull { row ->
            val p = row.split("|")
            p[0] == q || p[1].lowercase() == q || p[2].lowercase() == q
        } ?: elements118.firstOrNull { it.lowercase().contains(q) } ?: elements118[78]
        val p = match.split("|")
        return PowerToolExecutionResult(
            "Periodic Table (#${p[0]} of 118)",
            "${p[2]} (${p[1]}) — Atomic #${p[0]}",
            "Atomic Mass: ${p[3]} u • Category: ${p[4]}"
        )
    }

    private fun computeIdealGas(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val n = nums.getOrElse(0) { 2.0 }
        val t = nums.getOrElse(1) { 298.15 }
        val v = nums.getOrElse(2) { 24.47 }.coerceAtLeast(0.0001)
        val r = 0.082057366 // L·atm/(mol·K)
        val pAtm = (n * r * t) / v
        val pKpa = pAtm * 101.325
        return PowerToolExecutionResult(
            "Ideal Gas Law (PV = nRT)",
            "P = ${fmt(pAtm)} atm (${fmt(pKpa)} kPa)",
            "Given n=${fmt(n)} mol, T=${fmt(t)} K, V=${fmt(v)} L"
        )
    }

    private fun computeProjectile(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val v0 = nums.getOrElse(0) { 45.0 }
        val deg = nums.getOrElse(1) { 45.0 }
        val rad = Math.toRadians(deg)
        val g = 9.80665
        val tFlight = (2 * v0 * sin(rad)) / g
        val hMax = (v0 * sin(rad)).pow(2) / (2 * g)
        val range = (v0 * v0 * sin(2 * rad)) / g
        return PowerToolExecutionResult(
            "Projectile Motion (g = 9.81 m/s²)",
            "Range: ${fmt(range)} m • Max Height: ${fmt(hMax)} m",
            "Flight Time: ${fmt(tFlight)} s • Vx = ${fmt(v0 * cos(rad))} m/s • Vy = ${fmt(v0 * sin(rad))} m/s"
        )
    }

    private fun computeMechEnergy(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val m = nums.getOrElse(0) { 75.0 }
        val v = nums.getOrElse(1) { 10.0 }
        val h = nums.getOrElse(2) { 20.0 }
        val ke = 0.5 * m * v * v
        val pe = m * 9.80665 * h
        return PowerToolExecutionResult(
            "Mechanical Energy",
            "KE = ${fmt(ke)} J • PE = ${fmt(pe)} J",
            "Total Energy: ${fmt(ke + pe)} J (${fmt((ke + pe) / 1000.0)} kJ)"
        )
    }

    private fun computeDecibel(input: String): PowerToolExecutionResult {
        val ratio = parseNums(input).firstOrNull()?.coerceAtLeast(0.000001) ?: 100.0
        val dbPower = 10.0 * log10(ratio)
        val dbAmp = 20.0 * log10(ratio)
        return PowerToolExecutionResult(
            "Decibel Ratio Calculator",
            "Power Gain: ${fmt(dbPower)} dB • Voltage/Amp: ${fmt(dbAmp)} dB",
            "Ratio = ${fmt(ratio)}× (+3 dB ≈ 2× power, +10 dB = 10× power)"
        )
    }

    private fun convertAstroDistance(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val v = nums.firstOrNull() ?: 4.24
        val low = input.lowercase(Locale.US)
        val ly = when {
            low.contains("pc") || low.contains("parsec") -> v * 3.26156
            low.contains("au") -> v / 63241.077
            else -> v
        }
        val pc = ly / 3.26156
        val au = ly * 63241.077
        val kmBillion = ly * 9460.73
        return PowerToolExecutionResult(
            "Astronomical Distance",
            "${fmt(ly)} Light-Years = ${fmt(pc)} Parsecs",
            "${fmt(au)} AU • ${fmt(kmBillion)} Billion km"
        )
    }

    private fun computeBatterySolar(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val mah = nums.getOrElse(0) { 5000.0 }
        val volt = nums.getOrElse(1) { 3.85 }
        val watts = nums.getOrElse(2) { 30.0 }.coerceAtLeast(0.5)
        val wh = (mah * volt) / 1000.0
        val chargeHours = (wh / watts) * 1.18 // ~85% efficiency
        val solarDailyKwh = (watts * 4.5) / 1000.0
        return PowerToolExecutionResult(
            "Battery & Solar Estimator",
            "Capacity: ${fmt(wh)} Wh • Charge Time: ~${fmt(chargeHours)} hrs",
            "At ${fmt(watts)}W solar panel (~4.5 peak sun hrs): ~${fmt(solarDailyKwh)} kWh/day"
        )
    }

    private fun computeScreenPpi(input: String): PowerToolExecutionResult {
        val nums = parseNums(input)
        val w = nums.getOrElse(0) { 2400.0 }.coerceAtLeast(1.0)
        val h = nums.getOrElse(1) { 1080.0 }.coerceAtLeast(1.0)
        val diag = nums.getOrElse(2) { 6.5 }.coerceAtLeast(0.5)
        val diagPx = sqrt(w * w + h * h)
        val ppi = diagPx / diag
        val mp = (w * h) / 1_000_000.0
        val ratio = max(w, h) / minOf(w, h)
        return PowerToolExecutionResult(
            "Display Density & Aspect Ratio",
            "${ppi.roundToInt()} PPI (Dot Pitch: ${fmt(25.4 / ppi)} mm)",
            "Total: ${fmt(mp)} MP • Aspect Ratio: ${fmt(ratio)}:1"
        )
    }

    private fun computeAgeAndDays(input: String): PowerToolExecutionResult {
        val fmtDate = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parts = input.split("|").map { it.trim() }
        val d1 = runCatching { fmtDate.parse(parts[0]) }.getOrNull() ?: Date(946684800000L) // 2000-01-01
        val d2 = if (parts.size >= 2) runCatching { fmtDate.parse(parts[1]) }.getOrNull() ?: Date() else Date()
        val diffMs = abs(d2.time - d1.time)
        val totalDays = diffMs / 86_400_000L
        val years = totalDays / 365
        val remDays = totalDays % 365
        val months = remDays / 30
        val dayName = SimpleDateFormat("EEEE", Locale.US).format(d1)
        return PowerToolExecutionResult(
            "Exact Age & Date Difference",
            "$years yrs, $months mos (${totalDays} total days)",
            "Start date was a $dayName • ≈ ${totalDays * 24} hours"
        )
    }

    private fun findMeetingOverlap(input: String): PowerToolExecutionResult {
        val baseUtc = input.filter { it.isDigit() }.toIntOrNull()?.coerceIn(0, 23) ?: 13
        val zones = listOf(
            "Kathmandu (UTC+5:45)" to "Asia/Kathmandu",
            "London (UTC)" to "Europe/London",
            "New York (ET)" to "America/New_York",
            "New Delhi (IST)" to "Asia/Kolkata",
            "Tokyo (JST)" to "Asia/Tokyo"
        )
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.HOUR_OF_DAY, baseUtc)
            set(Calendar.MINUTE, 0)
        }
        val lines = zones.joinToString("\n") { (label, id) ->
            val f = SimpleDateFormat("HH:mm (h:mm a)", Locale.US).apply { timeZone = TimeZone.getTimeZone(id) }
            "$label → ${f.format(cal.time)}"
        }
        return PowerToolExecutionResult(
            "Global Meeting Time Overlap (UTC $baseUtc:00)",
            lines,
            "Best EU/South-Asia/US-East overlap is typically 13:00–14:30 UTC"
        )
    }

    // ==================== FINANCE, MORTGAGE, FIRE & CRYPTO ====================

    private fun computeMortgageAmort(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val price = n.getOrElse(0) { 450000.0 }
        val downPct = n.getOrElse(1) { 20.0 }
        val ratePct = n.getOrElse(2) { 6.5 }
        val years = n.getOrElse(3) { 30.0 }.coerceAtLeast(1.0)
        val principal = price * (1.0 - downPct / 100.0)
        val mr = ratePct / 1200.0
        val months = years * 12.0
        val pmt = if (mr == 0.0) principal / months else principal * mr * (1 + mr).pow(months) / ((1 + mr).pow(months) - 1)
        val totalPaid = pmt * months
        val firstMonthInterest = principal * mr
        val firstMonthPrincipal = pmt - firstMonthInterest
        return PowerToolExecutionResult(
            "Mortgage Amortization",
            "Monthly P&I: $${fmtMoney(pmt)} (Loan $${fmtMoney(principal)})",
            "Month 1 Split: $${fmtMoney(firstMonthPrincipal)} principal / $${fmtMoney(firstMonthInterest)} interest • Lifetime Interest: $${fmtMoney(totalPaid - principal)}"
        )
    }

    private fun computeInflation(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val amt = n.getOrElse(0) { 10000.0 }
        val rate = n.getOrElse(1) { 5.5 } / 100.0
        val yrs = n.getOrElse(2) { 10.0 }
        val futureEquivalent = amt * (1 + rate).pow(yrs)
        val realValue = amt / (1 + rate).pow(yrs)
        return PowerToolExecutionResult(
            "Inflation & Purchasing Power",
            "Future Cost: $${fmtMoney(futureEquivalent)}",
            "$${fmtMoney(amt)} today will have $${fmtMoney(realValue)} purchasing power in ${fmt(yrs)} yrs @ ${fmt(rate * 100)}% inflation"
        )
    }

    private fun computeFireNumber(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val spend = n.getOrElse(0) { 36000.0 }
        val saved = n.getOrElse(1) { 120000.0 }
        val annualSave = n.getOrElse(2) { 24000.0 }.coerceAtLeast(1.0)
        val fireTarget = spend * 25.0 // 4% safe withdrawal rate
        var bal = saved
        var yrs = 0
        while (bal < fireTarget && yrs < 80) {
            bal = bal * 1.07 + annualSave
            yrs++
        }
        return PowerToolExecutionResult(
            "FIRE Independence Target (4% Rule)",
            "FIRE Number: $${fmtMoney(fireTarget)} (~$yrs years @ 7% return)",
            "Progress: ${fmt((saved / fireTarget.coerceAtLeast(1.0)) * 100)}% funded • Monthly Safe Spend: $${fmtMoney(spend / 12.0)}"
        )
    }

    private fun computeEmergencyRunway(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val exp = n.getOrElse(0) { 1800.0 }.coerceAtLeast(1.0)
        val cash = n.getOrElse(1) { 9500.0 }
        val months = cash / exp
        val target6 = exp * 6.0
        val gap = (target6 - cash).coerceAtLeast(0.0)
        return PowerToolExecutionResult(
            "Emergency Fund Runway",
            "Runway: ${fmt(months)} months",
            "6-Month Target: $${fmtMoney(target6)} (Gap: $${fmtMoney(gap)}) • 12-Month Target: $${fmtMoney(exp * 12.0)}"
        )
    }

    private fun computeCryptoDca(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val invested = n.getOrElse(0) { 2500.0 }
        val buy = n.getOrElse(1) { 42000.0 }.coerceAtLeast(0.000001)
        val cur = n.getOrElse(2) { 96000.0 }
        val units = invested / buy
        val value = units * cur
        val pl = value - invested
        val pct = (pl / invested.coerceAtLeast(0.01)) * 100.0
        return PowerToolExecutionResult(
            "Crypto / Stock DCA & P/L",
            "Value: $${fmtMoney(value)} (${if (pl >= 0) "+" else ""}${fmt(pct)}%)",
            "Net P/L: ${if (pl >= 0) "+" else ""}$${fmtMoney(pl)} • Units Held: ${String.format(Locale.US, "%.6f", units)}"
        )
    }

    private fun computeFreelanceRate(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val target = n.getOrElse(0) { 90000.0 }
        val hrsWk = n.getOrElse(1) { 28.0 }.coerceAtLeast(1.0)
        val taxPct = n.getOrElse(2) { 25.0 }.coerceIn(0.0, 70.0)
        val grossNeeded = target / (1.0 - taxPct / 100.0)
        val billableHrsYr = hrsWk * 48.0 // 4 weeks vacation/holidays
        val hourly = grossNeeded / billableHrsYr
        return PowerToolExecutionResult(
            "Freelance Billable Rate",
            "Minimum Hourly Rate: $${fmtMoney(hourly)}/hr",
            "Day Rate (8h): $${fmtMoney(hourly * 8)} • Gross Revenue Needed: $${fmtMoney(grossNeeded)} (${billableHrsYr.roundToInt()} billable hrs/yr)"
        )
    }

    private fun computeMarkupMargin(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val cost = n.getOrElse(0) { 60.0 }.coerceAtLeast(0.01)
        val sell = n.getOrElse(1) { 100.0 }.coerceAtLeast(0.01)
        val profit = sell - cost
        val margin = (profit / sell) * 100.0
        val markup = (profit / cost) * 100.0
        return PowerToolExecutionResult(
            "Markup vs Gross Margin",
            "Profit: $${fmtMoney(profit)} • Margin: ${fmt(margin)}% • Markup: ${fmt(markup)}%",
            "Cost $${fmtMoney(cost)} → Sell $${fmtMoney(sell)}"
        )
    }

    private fun computeDividendYield(input: String): PowerToolExecutionResult {
        val n = parseNums(input)
        val portfolio = n.getOrElse(0) { 100000.0 }
        val yieldPct = n.getOrElse(1) { 4.2 }
        val annual = portfolio * (yieldPct / 100.0)
        val drip10 = portfolio * (1.0 + yieldPct / 100.0).pow(10.0)
        return PowerToolExecutionResult(
            "Dividend Passive Income",
            "Annual: $${fmtMoney(annual)} ($${fmtMoney(annual / 12.0)}/mo)",
            "With 10-Yr DRIP reinvestment: $${fmtMoney(drip10)} portfolio → $${fmtMoney(drip10 * yieldPct / 100.0)}/yr"
        )
    }

    // ==================== PURE UTILITIES ====================

    private fun decodeBase64UrlPure(raw: String): ByteArray {
        val std = raw.replace('-', '+').replace('_', '/').let { s ->
            val mod = s.length % 4
            if (mod == 0) s else s + "=".repeat(4 - mod)
        }
        val table = IntArray(128) { -1 }
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        chars.forEachIndexed { idx, c -> table[c.code] = idx }
        val out = mutableListOf<Byte>()
        var i = 0
        while (i + 3 < std.length) {
            val a = table[std[i].code.coerceIn(0, 127)].coerceAtLeast(0)
            val b = table[std[i + 1].code.coerceIn(0, 127)].coerceAtLeast(0)
            val c = if (std[i + 2] == '=') -1 else table[std[i + 2].code.coerceIn(0, 127)]
            val d = if (std[i + 3] == '=') -1 else table[std[i + 3].code.coerceIn(0, 127)]
            val triple = (a shl 18) or (b shl 12) or ((if (c < 0) 0 else c) shl 6) or (if (d < 0) 0 else d)
            out.add(((triple shr 16) and 0xFF).toByte())
            if (c >= 0) out.add(((triple shr 8) and 0xFF).toByte())
            if (d >= 0) out.add((triple and 0xFF).toByte())
            i += 4
        }
        return out.toByteArray()
    }

    private fun parseNums(input: String): List<Double> =
        Regex("-?\\d+(?:\\.\\d+)?").findAll(input).mapNotNull { it.value.toDoubleOrNull() }.toList()

    private fun fmt(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else String.format(Locale.US, "%.2f", v)

    private fun fmtMoney(v: Double): String = String.format(Locale.US, "%,.2f", v)
}
