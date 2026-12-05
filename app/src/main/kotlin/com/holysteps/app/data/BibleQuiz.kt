package com.holysteps.app.data

import kotlin.random.Random

// ═══════════════════════════════════════════════════════════════════════════════
// Daily Bible quiz: three questions a day, the same three for everyone (so friends can compare), about 30 seconds.
// Correct answers earn points and count toward the week's Faith League "verses" score. Pure logic (unit tested).
// ═══════════════════════════════════════════════════════════════════════════════

data class QuizQuestion(val question: String, val answer: String, val wrong: List<String>, val reference: String)

private fun q(question: String, answer: String, w1: String, w2: String, w3: String, ref: String) =
    QuizQuestion(question, answer, listOf(w1, w2, w3), ref)

object BibleQuiz {
    const val PER_DAY = 3
    const val POINTS_EACH = 5
    const val PERFECT_BONUS = 10
    private const val EPOCH = "2026-01-01"

    val ALL: List<QuizQuestion> = listOf(
        // ── Beginnings ──
        q("What did God create on the first day?", "Light", "The sun", "Animals", "Man", "Genesis 1:3"),
        q("What did God make Eve from?", "One of Adam's ribs", "Dust of the ground", "Clay", "A tree", "Genesis 2:22"),
        q("Who killed Abel?", "Cain", "Seth", "Adam", "Lamech", "Genesis 4:8"),
        q("Who built the ark?", "Noah", "Moses", "Abraham", "Enoch", "Genesis 6:14"),
        q("How many days and nights did it rain in the flood?", "40", "7", "12", "100", "Genesis 7:12"),
        q("Where did the ark come to rest?", "The mountains of Ararat", "Mount Sinai", "Mount Carmel", "Mount Zion", "Genesis 8:4"),
        q("What did the dove bring back to Noah?", "An olive leaf", "A fig", "A stone", "A cedar twig", "Genesis 8:11"),
        q("What sign did God set in the sky after the flood?", "A rainbow", "A star", "A cloud", "A comet", "Genesis 9:13"),
        q("Who lived the longest, 969 years?", "Methuselah", "Noah", "Adam", "Enoch", "Genesis 5:27"),
        q("Who was Abraham's wife?", "Sarah", "Rebekah", "Rachel", "Leah", "Genesis 17:15"),
        q("Which son was born to Abraham and Sarah in their old age?", "Isaac", "Ishmael", "Jacob", "Esau", "Genesis 21:3"),
        q("What happened to Lot's wife when she looked back?", "She became a pillar of salt", "She went blind", "She was carried off", "She fell asleep", "Genesis 19:26"),
        q("Which two cities did God destroy with fire?", "Sodom and Gomorrah", "Tyre and Sidon", "Nineveh and Babylon", "Jericho and Ai", "Genesis 19:24"),
        q("Who tricked his father to get his brother's blessing?", "Jacob", "Esau", "Joseph", "Reuben", "Genesis 27"),
        q("What did Jacob dream about at Bethel?", "A ladder reaching to heaven", "Seven fat cows", "A burning bush", "A great flood", "Genesis 28:12"),
        q("What new name did God give Jacob?", "Israel", "Abraham", "Judah", "Peter", "Genesis 32:28"),
        q("How many sons did Jacob have?", "12", "10", "7", "13", "Genesis 35:22"),
        q("What special gift did Jacob give Joseph?", "A coat of many colors", "A gold ring", "A sword", "A donkey", "Genesis 37:3"),
        q("Who was sold into slavery by his brothers?", "Joseph", "Benjamin", "Reuben", "Judah", "Genesis 37:28"),
        q("Whose dreams did Joseph explain, about cows and grain?", "Pharaoh's", "Nebuchadnezzar's", "Potiphar's", "Jacob's", "Genesis 41"),
        // ── Exodus and the wilderness ──
        q("Who led Israel out of Egypt?", "Moses", "Joshua", "Aaron", "Joseph", "Exodus 12–14"),
        q("How did God first speak to Moses in the wilderness?", "From a burning bush", "In a dream", "Through a prophet", "From a cloud", "Exodus 3:2"),
        q("Who was Moses' brother, who spoke for him?", "Aaron", "Joshua", "Caleb", "Levi", "Exodus 4:14"),
        q("Who was Moses' sister?", "Miriam", "Martha", "Deborah", "Zipporah", "Exodus 15:20"),
        q("How many plagues did God send on Egypt?", "10", "7", "12", "5", "Exodus 7–12"),
        q("What was the last plague on Egypt?", "Death of the firstborn", "Locusts", "Darkness", "Frogs", "Exodus 12:29"),
        q("Which sea did God part for Israel?", "The Red Sea", "The Dead Sea", "The Sea of Galilee", "The Mediterranean", "Exodus 14"),
        q("What food did God send from heaven in the wilderness?", "Manna", "Barley bread", "Figs", "Honeycomb", "Exodus 16:15"),
        q("On which mountain did Moses receive the Ten Commandments?", "Mount Sinai", "Mount Carmel", "Mount of Olives", "Mount Ararat", "Exodus 19–20"),
        q("What did Aaron make while Moses was on the mountain?", "A golden calf", "A bronze serpent", "A stone altar", "A silver idol", "Exodus 32:4"),
        q("How many years did Israel wander in the wilderness?", "40", "7", "12", "70", "Numbers 14:33"),
        q("Whose donkey spoke to him?", "Balaam's", "Abraham's", "Saul's", "Samson's", "Numbers 22:28"),
        // ── The Promised Land and the judges ──
        q("Who led Israel into the Promised Land after Moses?", "Joshua", "Caleb", "Aaron", "Gideon", "Joshua 1"),
        q("Whose walls fell down after Israel marched around them?", "Jericho's", "Ai's", "Jerusalem's", "Babylon's", "Joshua 6:20"),
        q("Who hid the two spies in Jericho?", "Rahab", "Ruth", "Deborah", "Miriam", "Joshua 2"),
        q("Which judge of Israel was a woman?", "Deborah", "Ruth", "Esther", "Hannah", "Judges 4:4"),
        q("What did Gideon use to test God's answer?", "A fleece of wool", "A staff", "A jar of oil", "A stone", "Judges 6:37"),
        q("How many men were left in Gideon's army?", "300", "3,000", "30", "12", "Judges 7:7"),
        q("Whose great strength was tied to his uncut hair?", "Samson's", "Gideon's", "David's", "Saul's", "Judges 16:17"),
        q("Who betrayed Samson to the Philistines?", "Delilah", "Jezebel", "Rahab", "Ruth", "Judges 16"),
        q("Who said, \"Whither thou goest, I will go\"?", "Ruth", "Naomi", "Esther", "Hannah", "Ruth 1:16"),
        q("Who was Ruth's mother-in-law?", "Naomi", "Orpah", "Hannah", "Sarah", "Ruth 1"),
        q("Whom did Ruth marry in Bethlehem?", "Boaz", "Obed", "Jesse", "Elkanah", "Ruth 4:13"),
        // ── Kings and prophets ──
        q("Who prayed for a son and gave him to the Lord?", "Hannah", "Sarah", "Elizabeth", "Rachel", "1 Samuel 1"),
        q("Which boy heard God calling his name at night?", "Samuel", "David", "Joseph", "Daniel", "1 Samuel 3"),
        q("Who was the first king of Israel?", "Saul", "David", "Solomon", "Samuel", "1 Samuel 10"),
        q("What instrument did David play for King Saul?", "A harp", "A trumpet", "A flute", "Cymbals", "1 Samuel 16:23"),
        q("Who killed the giant Goliath?", "David", "Saul", "Jonathan", "Samson", "1 Samuel 17"),
        q("How many smooth stones did David choose from the brook?", "5", "1", "3", "7", "1 Samuel 17:40"),
        q("Who was David's closest friend?", "Jonathan", "Absalom", "Nathan", "Joab", "1 Samuel 18:1"),
        q("Which prophet confronted David about Bathsheba?", "Nathan", "Samuel", "Elijah", "Isaiah", "2 Samuel 12"),
        q("Who was the son of David who rebelled against him?", "Absalom", "Solomon", "Jonathan", "Ishbosheth", "2 Samuel 15"),
        q("Which king asked God for wisdom?", "Solomon", "David", "Saul", "Hezekiah", "1 Kings 3:9"),
        q("Who built the first temple in Jerusalem?", "Solomon", "David", "Herod", "Nehemiah", "1 Kings 6"),
        q("What fed Elijah by the brook Cherith?", "Ravens", "Doves", "Eagles", "Angels", "1 Kings 17:6"),
        q("On which mountain did Elijah call down fire from heaven?", "Mount Carmel", "Mount Sinai", "Mount Hermon", "Mount Nebo", "1 Kings 18"),
        q("How was Elijah taken up to heaven?", "In a whirlwind", "On a cloud", "Up a ladder", "In his sleep", "2 Kings 2:11"),
        q("Who took up Elijah's mantle after him?", "Elisha", "Isaiah", "Jonah", "Gehazi", "2 Kings 2:13"),
        q("Naaman was healed by washing seven times in which river?", "The Jordan", "The Nile", "The Euphrates", "The Tigris", "2 Kings 5:14"),
        q("Which king was given 15 more years to live?", "Hezekiah", "Josiah", "Ahab", "Saul", "2 Kings 20:6"),
        q("How old was Josiah when he became king?", "8", "12", "16", "30", "2 Kings 22:1"),
        q("Who rebuilt the walls of Jerusalem?", "Nehemiah", "Ezra", "Haggai", "Daniel", "Nehemiah 2–6"),
        q("Which queen risked her life to save her people from Haman?", "Esther", "Vashti", "Jezebel", "Sheba", "Esther 4:16"),
        q("Who lost nearly everything yet would not curse God?", "Job", "Jonah", "Lot", "Solomon", "Job 1–2"),
        // ── Psalms, wisdom and the prophets ──
        q("Which book has 150 chapters?", "Psalms", "Proverbs", "Isaiah", "Genesis", "Psalms"),
        q("\"The LORD is my shepherd\" begins which psalm?", "Psalm 23", "Psalm 1", "Psalm 91", "Psalm 119", "Psalm 23:1"),
        q("Which is the longest chapter in the Bible?", "Psalm 119", "Psalm 23", "Isaiah 53", "Genesis 1", "Psalm 119"),
        q("\"Trust in the LORD with all thine heart\" is in which book?", "Proverbs", "Psalms", "Job", "Ecclesiastes", "Proverbs 3:5"),
        q("Which prophet wrote, \"a virgin shall conceive, and bear a son\"?", "Isaiah", "Jeremiah", "Micah", "Malachi", "Isaiah 7:14"),
        q("Which prophet named Bethlehem as the birthplace of the coming ruler?", "Micah", "Isaiah", "Hosea", "Amos", "Micah 5:2"),
        q("Which prophet saw a valley of dry bones come to life?", "Ezekiel", "Daniel", "Isaiah", "Jeremiah", "Ezekiel 37"),
        q("Who was thrown into the lions' den?", "Daniel", "Joseph", "Jeremiah", "Shadrach", "Daniel 6"),
        q("Who were thrown into the fiery furnace?", "Shadrach, Meshach and Abednego", "Peter, James and John", "Abraham, Isaac and Jacob", "Shem, Ham and Japheth", "Daniel 3"),
        q("Which king saw a hand writing on the wall?", "Belshazzar", "Nebuchadnezzar", "Darius", "Cyrus", "Daniel 5"),
        q("Who was swallowed by a great fish?", "Jonah", "Elijah", "Peter", "Jeremiah", "Jonah 1:17"),
        q("Which city did Jonah not want to preach to?", "Nineveh", "Babylon", "Tarshish", "Joppa", "Jonah 1:2"),
        q("How long was Jonah inside the fish?", "3 days and 3 nights", "1 day", "7 days", "40 days", "Jonah 1:17"),
        q("What is the last book of the Old Testament?", "Malachi", "Zechariah", "Daniel", "Nehemiah", "Malachi"),
        // ── The birth and early life of Jesus ──
        q("In which town was Jesus born?", "Bethlehem", "Nazareth", "Jerusalem", "Capernaum", "Luke 2:4–7"),
        q("Who first heard the angels announce Jesus' birth?", "Shepherds", "Wise men", "Priests", "Fishermen", "Luke 2:8–11"),
        q("What gifts did the wise men bring?", "Gold, frankincense and myrrh", "Silver, bread and wine", "Spices, oil and honey", "Jewels, cloth and gold", "Matthew 2:11"),
        q("Who was king of Judea when Jesus was born?", "Herod", "Pilate", "Caesar Augustus", "David", "Matthew 2:1"),
        q("Where did Joseph take Mary and Jesus to escape Herod?", "Egypt", "Babylon", "Rome", "Galilee", "Matthew 2:14"),
        q("In which town did Jesus grow up?", "Nazareth", "Bethlehem", "Bethany", "Jericho", "Matthew 2:23"),
        q("Where was 12-year-old Jesus found after three days?", "In the temple", "At the market", "By the sea", "In a synagogue in Nazareth", "Luke 2:46"),
        q("Who was the cousin who prepared the way for Jesus?", "John the Baptist", "James", "Andrew", "Zacchaeus", "Luke 1:36; Matthew 3:3"),
        q("What did John the Baptist eat in the wilderness?", "Locusts and wild honey", "Bread and fish", "Figs and dates", "Manna", "Matthew 3:4"),
        q("In which river was Jesus baptized?", "The Jordan", "The Nile", "The Euphrates", "The Kidron", "Matthew 3:13"),
        q("How long did Jesus fast in the wilderness?", "40 days", "7 days", "3 days", "12 days", "Matthew 4:2"),
        // ── The ministry of Jesus ──
        q("How many apostles did Jesus choose?", "12", "7", "10", "70", "Luke 6:13"),
        q("Who was Peter's brother?", "Andrew", "John", "James", "Philip", "Matthew 4:18"),
        q("Which brothers did Jesus call the sons of thunder?", "James and John", "Peter and Andrew", "Philip and Bartholomew", "Thomas and Matthew", "Mark 3:17"),
        q("What was Matthew's job before he followed Jesus?", "Tax collector", "Fisherman", "Tentmaker", "Carpenter", "Matthew 9:9"),
        q("Where did Jesus turn water into wine?", "Cana", "Bethany", "Nazareth", "Jericho", "John 2:1–11"),
        q("How many loaves fed the 5,000?", "5", "2", "7", "12", "Matthew 14:17"),
        q("How many fish fed the 5,000?", "2", "5", "3", "7", "Matthew 14:17"),
        q("Which disciple walked on the water toward Jesus?", "Peter", "John", "James", "Andrew", "Matthew 14:29"),
        q("Who came to talk with Jesus at night?", "Nicodemus", "Zacchaeus", "Lazarus", "Joseph of Arimathaea", "John 3:1–2"),
        q("Who climbed a sycamore tree to see Jesus?", "Zacchaeus", "Nicodemus", "Bartimaeus", "Matthew", "Luke 19:4"),
        q("Which blind beggar did Jesus heal near Jericho?", "Bartimaeus", "Lazarus", "Malchus", "Jairus", "Mark 10:46–52"),
        q("Whom did Jesus raise after four days in the tomb?", "Lazarus", "Jairus' daughter", "Dorcas", "Eutychus", "John 11"),
        q("Who were Lazarus' sisters?", "Mary and Martha", "Ruth and Naomi", "Leah and Rachel", "Anna and Elizabeth", "John 11:1"),
        q("What is the shortest verse in the King James Bible?", "\"Jesus wept.\"", "\"Rejoice evermore.\"", "\"Pray without ceasing.\"", "\"God is love.\"", "John 11:35"),
        q("Where did Jesus preach the Beatitudes?", "On a mountain", "In a boat", "In the temple", "In a synagogue", "Matthew 5:1–12"),
        q("Faith as small as what can move mountains?", "A grain of mustard seed", "A drop of water", "A grain of sand", "A barley seed", "Matthew 17:20"),
        q("How many times did Jesus tell Peter to forgive?", "Seventy times seven", "Seven times", "Three times", "Twelve times", "Matthew 18:22"),
        q("In the parable, who stopped to help the beaten man?", "A Samaritan", "A priest", "A Levite", "An innkeeper", "Luke 10:33"),
        q("How many sheep did the shepherd leave to find the lost one?", "99", "9", "49", "100", "Luke 15:4"),
        q("Which parable tells of a son who wasted his inheritance?", "The prodigal son", "The lost sheep", "The sower", "The talents", "Luke 15:11–32"),
        q("Who said, \"I am the way, the truth, and the life\"?", "Jesus", "Paul", "Peter", "John the Baptist", "John 14:6"),
        q("Which verse begins \"For God so loved the world\"?", "John 3:16", "Romans 8:28", "John 1:1", "Psalm 23:1", "John 3:16"),
        q("What did Jesus calm on the Sea of Galilee?", "A storm", "A crowd", "A fire", "A flood", "Mark 4:39"),
        // ── The cross and the resurrection ──
        q("Who betrayed Jesus?", "Judas Iscariot", "Peter", "Thomas", "Matthew", "Matthew 26:14–16"),
        q("For how many pieces of silver was Jesus betrayed?", "30", "10", "20", "50", "Matthew 26:15"),
        q("In which garden did Jesus pray before His arrest?", "Gethsemane", "Eden", "Bethany", "Siloam", "Matthew 26:36"),
        q("Who denied knowing Jesus three times?", "Peter", "Judas", "Thomas", "John", "Matthew 26:69–75"),
        q("Which Roman governor sentenced Jesus?", "Pontius Pilate", "Herod", "Felix", "Festus", "Matthew 27:26"),
        q("Who was made to carry Jesus' cross?", "Simon of Cyrene", "Simon Peter", "Joseph of Arimathaea", "John", "Luke 23:26"),
        q("What was the place of the crucifixion called?", "Golgotha", "Gethsemane", "Bethel", "Mount Nebo", "Matthew 27:33"),
        q("In whose new tomb was Jesus laid?", "Joseph of Arimathaea's", "Lazarus'", "Peter's", "Pilate's", "Matthew 27:57–60"),
        q("To whom did the risen Jesus appear first?", "Mary Magdalene", "Peter", "Thomas", "His mother Mary", "John 20:14–16"),
        q("Which disciple would not believe until he saw Jesus' wounds?", "Thomas", "Peter", "Andrew", "Philip", "John 20:24–29"),
        q("How many days did Jesus appear on earth before His ascension?", "40", "3", "7", "50", "Acts 1:3"),
        // ── The early church ──
        q("What came on the disciples at Pentecost?", "The Holy Spirit, with tongues like fire", "A great earthquake", "A flood", "A pillar of cloud", "Acts 2:1–4"),
        q("Who preached at Pentecost, when about 3,000 believed?", "Peter", "Paul", "Stephen", "John", "Acts 2:41"),
        q("Who was the first Christian martyr?", "Stephen", "James", "Peter", "Paul", "Acts 7:59–60"),
        q("Where was Saul going when he met Jesus in a bright light?", "Damascus", "Jerusalem", "Rome", "Antioch", "Acts 9:3"),
        q("What was Paul's name before he became known as Paul?", "Saul", "Simon", "Silas", "Stephen", "Acts 13:9"),
        q("Whom did Peter raise from the dead at Joppa?", "Dorcas (Tabitha)", "Lydia", "Priscilla", "Eutychus", "Acts 9:36–41"),
        q("Where were the disciples first called Christians?", "Antioch", "Jerusalem", "Rome", "Corinth", "Acts 11:26"),
        q("What did Lydia sell?", "Purple cloth", "Pottery", "Perfume", "Bread", "Acts 16:14"),
        q("Where did Paul and Silas sing hymns in prison at midnight?", "Philippi", "Rome", "Ephesus", "Athens", "Acts 16:25"),
        q("Who fell from a window during Paul's long sermon?", "Eutychus", "Timothy", "Silas", "Barnabas", "Acts 20:9"),
        q("What was Paul's trade?", "Tentmaker", "Fisherman", "Carpenter", "Shepherd", "Acts 18:3"),
        q("Which young helper did Paul call his son in the faith?", "Timothy", "Titus", "Mark", "Luke", "1 Timothy 1:2"),
        q("Which gospel writer was a doctor?", "Luke", "Mark", "Matthew", "John", "Colossians 4:14"),
        // ── The letters and the whole Bible ──
        q("What is the first book of the Bible?", "Genesis", "Exodus", "Matthew", "Psalms", "Genesis"),
        q("What is the last book of the Bible?", "Revelation", "Jude", "Malachi", "Acts", "Revelation"),
        q("How many books are in the King James Bible as printed today?", "66", "39", "73", "27", "The whole Bible"),
        q("How many books are in the New Testament?", "27", "39", "66", "12", "The New Testament"),
        q("Which chapter is known as the love chapter?", "1 Corinthians 13", "Romans 8", "John 15", "Psalm 91", "1 Corinthians 13"),
        q("Which of these is part of the fruit of the Spirit?", "Love, joy, peace", "Wealth, power, fame", "Gold, silver, bronze", "Strength, speed, skill", "Galatians 5:22–23"),
        q("\"I can do all things through Christ which strengtheneth me\" is in which book?", "Philippians", "Romans", "Hebrews", "James", "Philippians 4:13"),
        q("\"The wages of sin is death\" is in which book?", "Romans", "Galatians", "Hebrews", "Proverbs", "Romans 6:23"),
        q("Which book defines faith as \"the substance of things hoped for\"?", "Hebrews", "James", "Romans", "1 Peter", "Hebrews 11:1"),
        q("On which island did John receive the Revelation?", "Patmos", "Cyprus", "Crete", "Malta", "Revelation 1:9"),
        q("Who wrote most of the New Testament letters?", "Paul", "Peter", "John", "James", "Romans–Philemon")
    )

    /** Day number since the quiz began; the same for everyone on the same date. */
    fun dayIndex(date: String): Int = SeasonDates.daysBetween(EPOCH, date)

    /** The bank in a fixed shuffled order, so days walk through every question before any repeats. */
    private val order: List<Int> by lazy { ALL.indices.shuffled(Random(2026)) }

    fun today(date: String): List<QuizQuestion> {
        val start = dayIndex(date) * PER_DAY
        return (0 until PER_DAY).map { ALL[order[(start + it).mod(ALL.size)]] }
    }

    /** The four answers in an order fixed for the day, so a reopened quiz looks the same. */
    fun options(question: QuizQuestion, date: String): List<String> =
        (question.wrong + question.answer).shuffled(Random((date + question.question).hashCode()))

    fun points(score: Int): Int = score * POINTS_EACH + if (score == PER_DAY) PERFECT_BONUS else 0

    /** Days in a row the quiz was played, ending today (or yesterday while today is still open). */
    fun streak(playedDates: Set<String>, today: String): Int {
        var day = if (today in playedDates) today else SeasonDates.plusDays(today, -1)
        var n = 0
        while (day in playedDates) { n++; day = SeasonDates.plusDays(day, -1) }
        return n
    }

    /** Correct answers since [weekStart] (yyyy-MM-dd), for the Faith League score. */
    fun weekCorrect(log: Map<String, Int>, weekStart: String): Int = log.filterKeys { it >= weekStart }.values.sum()

    fun parseLog(raw: String): Map<String, Int> = raw.split("|").mapNotNull { e ->
        val (d, s) = e.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
        s.toIntOrNull()?.takeIf { it in 0..PER_DAY }?.let { d to it }
    }.toMap()

    fun encodeLog(log: Map<String, Int>): String = log.toSortedMap().entries.toList().takeLast(90).joinToString("|") { "${it.key}:${it.value}" }
}
