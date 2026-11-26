package com.example.wastecoaplikasi.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Database(
    entities = [
        FoodItemEntity::class,
        ShoppingItemEntity::class,
        UserEntity::class,
        RecipeEntity::class,
        WasteLogEntity::class
        // Catatan: Jika di WasteCoEntities.kt kamu ada GamificationEntity atau ActivityLogEntity,
        // tambahkan koma di atas lalu tuliskan nama class-nya di sini juga.
    ],
    version = 6,
    exportSchema = false
)
abstract class WasteCoDatabase : RoomDatabase() {
    abstract fun wasteCoDao(): WasteCoDao

    companion object {
        @Volatile
        private var INSTANCE: WasteCoDatabase? = null

        internal val migration3To4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN shoppingItemId INTEGER")
            }
        }

        // Migrasi versi 4 ke 5 untuk kolom photoUri
        internal val migration4To5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE food_items ADD COLUMN photoUri TEXT")
            }
        }

        internal val migration5To6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "food_items", "photoUri")) {
                    db.execSQL("ALTER TABLE food_items ADD COLUMN photoUri TEXT")
                }
                if (!hasColumn(db, "shopping_items", "unitPrice")) {
                    db.execSQL("ALTER TABLE shopping_items ADD COLUMN unitPrice INTEGER")
                }
            }
        }

        private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
            db.query("PRAGMA table_info($table)").use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    if (cursor.getString(nameIndex) == column) return@use true
                }
                false
            }

        fun getDatabase(context: Context): WasteCoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    WasteCoDatabase::class.java,
                    "wasteco_database"
                )
                    .addMigrations(migration3To4, migration4To5, migration5To6)
                    .addCallback(SeedDatabaseCallback())
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                INSTANCE = instance
                instance
            }
        }

        // Dipanggil oleh WasteCoViewModel agar katalog resep otomatis terisi & ter-update ke database
        suspend fun ensureRecipesPopulated(dao: WasteCoDao) {
            val defaults = defaultTenRecipes()
            if (dao.getRecipeCount() == 0) {
                dao.insertRecipes(defaults)
                return
            }

            val existingTitles: Set<String> = INSTANCE?.let { db ->
                runCatching {
                    val titles = mutableSetOf<String>()
                    db.openHelper.readableDatabase.query("SELECT title FROM recipes").use { cursor ->
                        val titleIdx = cursor.getColumnIndex("title")
                        if (titleIdx >= 0) {
                            while (cursor.moveToNext()) {
                                val rawTitle = cursor.getString(titleIdx)
                                if (!rawTitle.isNullOrBlank()) {
                                    titles.add(rawTitle.trim().lowercase())
                                }
                            }
                        }
                    }
                    titles.toSet()
                }.getOrElse { emptySet<String>() }
            } ?: emptySet<String>()

            val missingDefaults = defaults.filter { it.title.trim().lowercase() !in existingTitles }
            if (missingDefaults.isNotEmpty()) {
                dao.insertRecipes(missingDefaults)
            }
        }

        fun defaultTenRecipes(): List<RecipeEntity> = listOf(
            RecipeEntity(
                title = "Creamy Tomato Chicken",
                category = "Main Course",
                cookingTime = "25 Mins",
                ingredientsRaw = "Chicken Breast (300 gr)|Tomatoes (2 pcs)|Garlic (3 cloves)|Fresh Milk (100 ml)|Salt & Pepper",
                stepsRaw = "Potong dadu dada ayam dan bumbui dengan garam serta lada.|Tumis bawang putih cincang hingga harum.|Masukkan ayam, masak hingga berubah warna kecokelatan.|Masukkan potongan tomat dan susu segar, aduk hingga mengental.|Angkat dan sajikan selagi hangat."
            ),
            RecipeEntity(
                title = "Garlic Butter Vegetable Stir-Fry",
                category = "Healthy",
                cookingTime = "15 Mins",
                ingredientsRaw = "Broccoli (150 gr)|Carrots (1 pc)|Garlic (2 cloves)|Butter (1 tbsp)|Soy Sauce (1 tbsp)",
                stepsRaw = "Potong brokoli dan iris tipis wortel, lalu cuci bersih.|Lelehkan mentega di wajan dan tumis bawang putih hingga wangi.|Masukkan wortel terlebih dahulu selama 2 menit, lalu masukkan brokoli.|Tambahkan kecap asin dan sedikit air, aduk cepat selama 3 menit hingga renyah."
            ),
            RecipeEntity(
                title = "Fluffy Spinach & Cheese Omelette",
                category = "Breakfast",
                cookingTime = "10 Mins",
                ingredientsRaw = "Eggs (3 pcs)|Spinach (1 handful)|Cheddar Cheese (30 gr)|Fresh Milk (2 tbsp)|Butter (1 tsp)",
                stepsRaw = "Kocok lepas telur bersama susu dan sejumput garam.|Tumis bayam sebentar hingga layu di teflon bermentega.|Tuang adonan telur ke atas bayam dengan api kecil.|Taburkan keju parut di tengah, lipat telur setelah bagian bawah matang."
            ),
            RecipeEntity(
                title = "Banana Oat Pancakes",
                category = "Snack & Dessert",
                cookingTime = "15 Mins",
                ingredientsRaw = "Ripe Banana (2 pcs)|Eggs (2 pcs)|Rolled Oats (60 gr)|Fresh Milk (30 ml)|Honey (1 tbsp)",
                stepsRaw = "Haluskan pisang matang menggunakan garpu hingga lembut.|Campurkan telur, oat, dan susu lalu aduk hingga menjadi adonan kental.|Panaskan teflon anti lengket, tuang 1 sendok sayur adonan.|Masak 2 menit tiap sisi hingga kecokelatan, sajikan dengan madu."
            ),
            RecipeEntity(
                title = "Classic Egg Fried Rice",
                category = "Main Course",
                cookingTime = "15 Mins",
                ingredientsRaw = "Cooked Rice (1 plate)|Eggs (2 pcs)|Garlic (2 cloves)|Spring Onion (1 stalk)|Soy Sauce (1 tbsp)",
                stepsRaw = "Orak-arik telur di wajan panas lalu sisihkan di pinggir wajan.|Tumis bawang putih cincang hingga harum.|Masukkan nasi putih dingin, aduk rata dengan telur.|Tambahkan kecap asin, garam, dan irisan daun bawang, masak dengan api besar selama 3 menit."
            ),
            RecipeEntity(
                title = "Tofu & Mushroom Soy Glaze",
                category = "Healthy",
                cookingTime = "20 Mins",
                ingredientsRaw = "Tofu (200 gr)|Mushroom (100 gr)|Garlic (2 cloves)|Soy Sauce (2 tbsp)|Sesame Oil (1 tsp)",
                stepsRaw = "Potong tahu bentuk dadu dan goreng setengah kering.|Tumis bawang putih dan irisan jamur hingga layu.|Masukkan tahu goreng, kecap asin, dan sedikit air.|Masak hingga kuah menyusut dan meresap, beri minyak wijen sebelum diangkat."
            ),
            RecipeEntity(
                title = "Creamy Potato & Carrot Soup",
                category = "Soup",
                cookingTime = "30 Mins",
                ingredientsRaw = "Potatoes (2 pcs)|Carrots (1 pc)|Onion (1/2 pc)|Fresh Milk (150 ml)|Butter (1 tbsp)",
                stepsRaw = "Kupas dan potong dadu kentang, wortel, serta bawang bombay.|Tumis bawang bombay dengan mentega hingga transparan.|Masukkan kentang, wortel, dan 300 ml air, rebus hingga empuk.|Haluskan sebagian atau seluruhnya, tuang susu, aduk hingga mendidih perlahan."
            ),
            RecipeEntity(
                title = "Honey Soy Glazed Salmon",
                category = "Main Course",
                cookingTime = "20 Mins",
                ingredientsRaw = "Salmon Fillet (200 gr)|Honey (1 tbsp)|Soy Sauce (1.5 tbsp)|Garlic (2 cloves)|Lemon Juice (1 tsp)",
                stepsRaw = "Campurkan madu, kecap asin, bawang putih parut, dan air lemon untuk saus.|Pan-sear fillet salmon dengan sedikit minyak selama 3-4 menit tiap sisi.|Tuangkan campuran saus ke wajan hingga mengkaramel menyelimuti salmon.|Angkat dan sajikan bersama nasi hangat."
            ),
            RecipeEntity(
                title = "Fresh Apple & Yogurt Parfait",
                category = "Snack & Dessert",
                cookingTime = "5 Mins",
                ingredientsRaw = "Plain Yogurt (150 gr)|Apples (1 pc)|Granola / Oats (30 gr)|Honey (1 tsp)",
                stepsRaw = "Potong dadu buah apel segar.|Susun yogurt di dasar gelas saji.|Tambahkan lapisan potongan apel dan granola secara bergantian.|Siram madu di bagian atas dan sajikan dingin."
            ),
            RecipeEntity(
                title = "Beef & Bell Pepper Blackpepper",
                category = "Main Course",
                cookingTime = "25 Mins",
                ingredientsRaw = "Sliced Beef (200 gr)|Bell Pepper (1 pc)|Onion (1/2 pc)|Garlic (2 cloves)|Blackpepper Sauce (2 tbsp)",
                stepsRaw = "Marinasi irisan daging sapi dengan saus lada hitam selama 10 menit.|Tumis bawang putih dan bawang bombay hingga harum.|Masukkan daging sapi dan masak dengan api besar hingga berubah warna.|Tambahkan potongan paprika, aduk cepat 2 menit agar tetap segar dan renyah."
            ),
            RecipeEntity(
                title = "Crispy Garlic Potato Wedges",
                category = "Snack & Dessert",
                cookingTime = "25 Mins",
                ingredientsRaw = "Potatoes (2 pcs)|Garlic (2 cloves)|Cooking Oil (2 tbsp)|Salt & Pepper",
                stepsRaw = "Cuci bersih kentang dan potong memanjang seperti wedges tanpa dikupas.|Campurkan kentang dengan bawang putih cincang, minyak, garam, dan lada.|Panggang atau goreng hingga bagian luar renyah dan bagian dalam empuk.|Angkat, tiriskan, lalu sajikan hangat."
            ),
            RecipeEntity(
                title = "Tomato & Spinach Egg Scramble",
                category = "Breakfast",
                cookingTime = "10 Mins",
                ingredientsRaw = "Eggs (2 pcs)|Tomatoes (1 pc)|Spinach (1 handful)|Garlic (1 clove)|Butter (1 tsp)",
                stepsRaw = "Potong dadu tomat dan kocok lepas telur dengan sedikit garam.|Lelehkan mentega, tumis bawang putih dan tomat hingga agak lunak.|Masukkan bayam hingga layu, lalu tuang telur.|Aduk perlahan hingga telur matang lembut dan tetap juicy."
            ),
            RecipeEntity(
                title = "Warm Apple Cinnamon Oatmeal",
                category = "Breakfast",
                cookingTime = "12 Mins",
                ingredientsRaw = "Rolled Oats (60 gr)|Apples (1 pc)|Fresh Milk (150 ml)|Honey (1 tbsp)|Cinnamon (1/2 tsp)",
                stepsRaw = "Potong kecil apel dan masak bersama susu serta kayu manis dengan api kecil.|Masukkan rolled oats sambil terus diaduk selama 5-7 menit hingga mengental.|Matikan api, tambahkan madu, lalu aduk rata.|Sajikan hangat untuk sarapan praktis."
            ),
            RecipeEntity(
                title = "Savory Chicken & Spinach Soup",
                category = "Soup",
                cookingTime = "25 Mins",
                ingredientsRaw = "Chicken Breast (200 gr)|Spinach (1 handful)|Carrots (1 pc)|Garlic (2 cloves)|Water (400 ml)",
                stepsRaw = "Rebus dada ayam dan wortel hingga matang, lalu suwir ayam dan potong wortel.|Tumis bawang putih sebentar lalu masukkan ke dalam kuah kaldu.|Tambahkan bayam dan bumbui dengan garam serta lada.|Masak 2 menit hingga bayam layu lalu sajikan hangat."
            ),
            RecipeEntity(
                title = "Herb Garlic Roasted Chicken",
                category = "Main Course",
                cookingTime = "35 Mins",
                ingredientsRaw = "Chicken Breast (250 gr)|Garlic (3 cloves)|Butter (1 tbsp)|Lemon Juice (1 tsp)|Salt & Pepper",
                stepsRaw = "Lumuri dada ayam dengan garam, lada, air lemon, dan bawang putih cincang.|Lelehkan mentega di teflon dan panggang ayam hingga kecokelatan di kedua sisi.|Sirami ayam dengan lelehan mentega bawang putih selama memasak.|Pastikan bagian dalam ayam matang sempurna sebelum diangkat."
            ),
            RecipeEntity(
                title = "Crunchy Carrot & Apple Salad",
                category = "Healthy",
                cookingTime = "10 Mins",
                ingredientsRaw = "Carrots (1 pc)|Apples (1 pc)|Plain Yogurt (3 tbsp)|Lemon Juice (1 tsp)|Honey (1 tsp)",
                stepsRaw = "Parut kasar wortel dan iris tipis apel segar.|Campurkan yogurt, air lemon, dan madu sebagai dressing.|Aduk rata wortel dan apel bersama dressing hingga terbalut merata.|Sajikan langsung agar teksturnya tetap segar dan renyah."
            ),
            RecipeEntity(
                title = "Cheesy Baked Potato Halves",
                category = "Snack & Dessert",
                cookingTime = "30 Mins",
                ingredientsRaw = "Potatoes (2 pcs)|Cheddar Cheese (40 gr)|Butter (1 tbsp)|Spring Onion (1 stalk)",
                stepsRaw = "Belah dua kentang yang sudah direbus atau dikukus hingga empuk.|Kerok sedikit bagian tengah kentang, campur dengan mentega dan separuh keju.|Isi kembali kulit kentang dengan adonan, taburi sisa keju dan daun bawang.|Panggang hingga keju meleleh keemasan lalu sajikan."
            ),
            RecipeEntity(
                title = "Tomato Garlic Pasta Toss",
                category = "Main Course",
                cookingTime = "20 Mins",
                ingredientsRaw = "Pasta (150 gr)|Tomatoes (2 pcs)|Garlic (3 cloves)|Cooking Oil (1.5 tbsp)|Salt & Pepper",
                stepsRaw = "Rebus pasta hingga al dente, lalu tiriskan dan sisihkan sedikit air rebusannya.|Tumis bawang putih cincang dengan minyak hingga harum, lalu masukkan potongan tomat.|Masak tomat hingga hancur menjadi saus, lalu masukkan pasta dan sedikit air rebusan.|Aduk rata dengan garam dan lada, masak 2 menit lalu sajikan."
            ),
            RecipeEntity(
                title = "Golden Tofu & Veggie Bowl",
                category = "Healthy",
                cookingTime = "20 Mins",
                ingredientsRaw = "Tofu (200 gr)|Cooked Rice (1 plate)|Carrots (1 pc)|Spinach (1 handful)|Soy Sauce (1 tbsp)",
                stepsRaw = "Goreng potongan tahu hingga keemasan dan tiriskan.|Tumis wortel dan bayam sebentar dengan sedikit kecap asin.|Tata nasi hangat di mangkuk, lalu beri topping tahu dan sayuran tumis.|Sajikan selagi hangat sebagai menu bowl seimbang."
            ),
            RecipeEntity(
                title = "Creamy Milk & Banana Smoothie",
                category = "Snack & Dessert",
                cookingTime = "5 Mins",
                ingredientsRaw = "Ripe Banana (2 pcs)|Fresh Milk (200 ml)|Plain Yogurt (2 tbsp)|Honey (1 tbsp)",
                stepsRaw = "Potong-potong pisang matang lalu masukkan ke dalam blender.|Tambahkan susu segar, yogurt, dan madu.|Blender hingga halus dan lembut.|Tuang ke gelas dan sajikan dingin."
            )
        )
    }

    // Mengisi 10 item awal kulkas & resep saat database pertama kali dibuat
    private class SeedDatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    val dao = database.wasteCoDao()
                    val now = System.currentTimeMillis()
                    fun daysFromNow(d: Long) = now + TimeUnit.DAYS.toMillis(d) + TimeUnit.HOURS.toMillis(6)

                    val initialItems = listOf(
                        FoodItemEntity(name = "Tomatoes", amount = 3.0, unit = "pcs", category = "Vegetables", expirationDateMillis = daysFromNow(1)),
                        FoodItemEntity(name = "Chicken Breast", amount = 500.0, unit = "gr", category = "Protein", expirationDateMillis = daysFromNow(2)),
                        FoodItemEntity(name = "Fresh Milk", amount = 1.0, unit = "ltr", category = "Dairy", expirationDateMillis = daysFromNow(3)),
                        FoodItemEntity(name = "Spinach", amount = 250.0, unit = "gr", category = "Vegetables", expirationDateMillis = daysFromNow(4)),
                        FoodItemEntity(name = "Cheddar Cheese", amount = 200.0, unit = "gr", category = "Dairy", expirationDateMillis = daysFromNow(5)),
                        FoodItemEntity(name = "Eggs", amount = 10.0, unit = "pcs", category = "Protein", expirationDateMillis = daysFromNow(10)),
                        FoodItemEntity(name = "Carrots", amount = 1.0, unit = "kg", category = "Vegetables", expirationDateMillis = daysFromNow(12)),
                        FoodItemEntity(name = "Garlic", amount = 150.0, unit = "gr", category = "Spices", expirationDateMillis = daysFromNow(20)),
                        FoodItemEntity(name = "Potatoes", amount = 2.0, unit = "kg", category = "Vegetables", expirationDateMillis = daysFromNow(18)),
                        FoodItemEntity(name = "Apples", amount = 6.0, unit = "pcs", category = "Fruits", expirationDateMillis = daysFromNow(14))
                    )
                    initialItems.forEach { dao.insertFood(it) }
                    dao.insertShoppingItem(ShoppingItemEntity(name = "Cooking Oil", amount = 1.0, unit = "ltr"))
                    dao.insertShoppingItem(ShoppingItemEntity(name = "Onion", amount = 500.0, unit = "gr"))

                    // Isi katalog resep awal
                    ensureRecipesPopulated(dao)
                }
            }
        }
    }
}