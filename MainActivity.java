package com.example.lab4_v2;

// ІМПОРТИ
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import android.app.Activity;
import android.app.SearchManager; // Потрібен для інтенту Пошуку
import android.content.Context;
import android.content.Intent;
import android.net.Uri; // Потрібен для інтентів Карти (geo:) та Браузера (http:)
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import com.example.lab4_v2.databinding.ActivityMainBinding;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Calendar;

public class MainActivity extends AppCompatActivity {

    // "Прив'язка" до елементів .xml-файлу (замість findViewById)
    private ActivityMainBinding binding;

    // Назва файлу для збереження даних карток
    private static final String FILE_NAME = "card_data.txt";

    // Заголовок для таблиці у файлі
    private static final String TABLE_HEADER = "| Ім'я власника       | Номер картки         |\n|----------------------|----------------------|\n";

    // Прапорець, чи був заголовок вже записаний у файл
    private boolean headerWritten = false;

    // Сучасний обробник для отримання результату з іншої Activity (замість onActivityResult)
    // Він "слухає" результат, який поверне CardListActivity
    private ActivityResultLauncher<Intent> cardListLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Ініціалізуємо view binding для доступу до всіх View на екрані
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Перевіряємо, чи файл вже існує і має заголовок
        headerWritten = checkHeaderExists();

        // Встановлюємо слухача на кнопку "КУПИТИ"
        binding.buttonBuy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // При натисканні запускаємо метод валідації та оплати
                processPayment();
            }
        });

        // Викликаємо методи для налаштування окремих частин UI
        setupLegalTextLinks(); // Налаштування клікабельних посилань "Примітка..." та "Умови..."
        setupCountrySpinner(); // Налаштування випадаючого списку (спінера) для країн
        setupImplicitIntentButtons(); // Налаштування 5 кнопок з неявними інтентами
        setupCardListLauncher(); // Готуємо лаунчер до запуску Activity зі списком карток

        // Встановлюємо слухача на текстове поле "Додати кредитну чи дебетову картку"
        binding.titleAddCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Створюємо явний інтент для запуску CardListActivity
                Intent intent = new Intent(MainActivity.this, CardListActivity.class);

                // Запускаємо Activity і чекаємо на результат (який обробить `cardListLauncher`)
                cardListLauncher.launch(intent);
            }
        });
    }

    /**
     * Налаштовує ActivityResultLauncher.
     * спосіб обробки результатів, які повертаються з інших Activity.
     */
    private void setupCardListLauncher() {
        // Реєструємо "слухача" результату.
        cardListLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                // Це анонімний клас (колбек), який виконається, коли CardListActivity поверне результат
                new ActivityResultCallback<ActivityResult>() {
                    @Override
                    public void onActivityResult(ActivityResult result) {
                        // Перевіряємо, що користувач обрав картку (RESULT_OK), а не просто закрив вікно
                        if (result.getResultCode() == Activity.RESULT_OK) {
                            Intent data = result.getData();
                            if (data != null) {
                                // Отримуємо номер картки, який ми поклали в інтент у CardListActivity
                                String cardNumber = data.getStringExtra("selectedCardNumber");
                                // Встановлюємо цей номер у наше поле вводу
                                binding.editCardNumber.setText(cardNumber);
                                // Ховаємо помилку, якщо вона була
                                binding.errorCardNumber.setVisibility(View.GONE);
                            }
                        }
                    }
                });
    }

    /**
     * Створює клікабельні частини тексту ("Примітка про конфіденційність" та "Умови...")
     * в одному TextView.
     */
    private void setupLegalTextLinks() {
        String fullText = getString(R.string.legal_text_plain); // Весь текст
        String linkText1 = "Примітка про конфіденційність"; // Текст, який має бути посиланням 1
        String linkText2 = "Умови використання Google Payments"; // Текст, який має бути посиланням 2

        // Спеціальний клас для форматування частин рядка
        SpannableString ss = new SpannableString(fullText);

        // Створюємо об'єкт, який "слухатиме" натискання на першу частину тексту
        ClickableSpan clickableSpan1 = new ClickableSpan() {
            @Override
            public void onClick(View widget) {
                // При натисканні запускаємо LegalActivity з потрібними даними
                openLegalPage(
                        "Примітка про конфіденційність",
                        getString(R.string.privacy_policy_content), // Текст з strings.xml
                        "privacy_agreed" // Унікальний ключ для SharedPreferences
                );
            }
        };
        // Знаходимо позицію тексту і "прив'язуємо" до нього наш ClickableSpan
        int start1 = fullText.indexOf(linkText1);
        int end1 = start1 + linkText1.length();
        if(start1 != -1) { ss.setSpan(clickableSpan1, start1, end1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); }

        // Робимо те саме для другого посилання
        ClickableSpan clickableSpan2 = new ClickableSpan() {
            @Override
            public void onClick(View widget) {
                openLegalPage(
                        "Умови використання Google Payments",
                        getString(R.string.terms_of_service_content),
                        "terms_agreed"
                );
            }
        };
        int start2 = fullText.indexOf(linkText2);
        int end2 = start2 + linkText2.length();
        if(start2 != -1) { ss.setSpan(clickableSpan2, start2, end2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); }

        // Встановлюємо відформатований текст у наш TextView
        binding.textLegal.setText(ss);
        // Обов'язковий рядок, щоб посилання стали активними і реагували на натискання
        binding.textLegal.setMovementMethod(LinkMovementMethod.getInstance());
    }

    /**
     * Допоміжний метод для запуску LegalActivity з передачею даних.
     * @param title Заголовок для вікна LegalActivity
     * @param content Основний текст для LegalActivity
     * @param preferenceKey Ключ, за яким буде збережено стан CheckBox
     */
    private void openLegalPage(String title, String content, String preferenceKey) {
        // Створюємо Явний Інтент (ми точно знаємо, яку Activity запустити)
        Intent intent = new Intent(this, LegalActivity.class);

        // "Пакуємо" дані в інтент. LegalActivity зможе їх "розпакувати".
        intent.putExtra("PAGE_TITLE", title);
        intent.putExtra("PAGE_CONTENT", content);
        intent.putExtra("PREFERENCE_KEY", preferenceKey);

        // Запускаємо Activity
        startActivity(intent);
    }

    /**
     * Налаштовує спінер (випадаючий список) країн з кастомним адаптером.
     */
    private void setupCountrySpinner() {
        // Завантажуємо масив рядків з res/values/strings.xml
        CharSequence[] countries = getResources().getTextArray(R.array.countries_array);

        // Використовуємо наш кастомний HintSpinnerAdapter замість стандартного
        // Це потрібно, щоб приховати перший елемент ("Платіжна адреса") у випадаючому списку
        HintSpinnerAdapter adapter = new HintSpinnerAdapter(
                this,
                android.R.layout.simple_spinner_item, // Стандартний вигляд для обраного елемента
                countries
        );

        // Стандартний вигляд для елементів у випадаючому списку
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        // Встановлюємо наш адаптер у спінер
        binding.spinnerCountry.setAdapter(adapter);
    }

    /**
     * Налаштовує неявні інтенти (Implicit Intents) для 5 кнопок.
     * Неявний інтент - це "прохання" до системи виконати дію (напр. "показати карту"),
     * система сама знайде додаток, який це вміє (напр. Google Maps).
     */
    private void setupImplicitIntentButtons() {

        // 1. ЧАС: Відкриває системний додаток будильника/годинника
        binding.buttonTime.setOnClickListener(v -> {
            Intent intent = new Intent(AlarmClock.ACTION_SHOW_ALARMS);
            startActivity(intent);
        });

        // 2. ДАТА: Відкриває системний календар
        binding.buttonDate.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_APP_CALENDAR);
            startActivity(intent);
        });

        // 3. ДЗВІНОК: Відкриває "дзвонилку" (телефон)
        binding.buttonCall.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_DIAL);
            startActivity(intent);
        });

        // 4. МІСЦЕЗНАХОДЖЕННЯ (КАРТА)
        binding.buttonLocation.setOnClickListener(v -> {
            // Спеціальний 'geo' URI, який розуміють картографічні додатки
            // "q=my location" - це запит на показ поточного місцезнаходження
            Uri gmmIntentUri = Uri.parse("geo:0,0?q=my location");
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);

            // **Важливо**: Перевіряємо, чи є на телефоні хоч один додаток, що може обробити цей інтент.
            // Це потрібно, щоб додаток не "впав", якщо Google Maps не встановлено.
            // (Потребує <queries> в AndroidManifest.xml для Android 11+)
            if (mapIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                Toast.makeText(this, "Не знайдено додаток для карт", Toast.LENGTH_SHORT).show();
            }
        });

        // 5. ПОГОДА (через браузер)
        binding.buttonWeather.setOnClickListener(v -> {
            // Формуємо URL для пошуку погоди в Google
            String url = "https://www.google.com/search?q=погода";
            Uri webpage = Uri.parse(url);

            // Стандартний інтент для відкриття посилання
            Intent intent = new Intent(Intent.ACTION_VIEW, webpage);

            // Перевіряємо, чи є хоч один браузер
            // (Потребує <queries> в AndroidManifest.xml)
            if (intent.resolveActivity(getPackageManager()) != null) {
                startActivity(intent);
            } else {
                // Це спрацює, лише якщо на телефоні взагалі немає браузера (майже неможливо)
                Toast.makeText(this, "Не знайдено веб-браузер", Toast.LENGTH_SHORT).show();
            }
        });
    }


    /**
     * Обробляє натискання кнопки "КУПИТИ".
     * Виконує повну валідацію всіх полів.
     * Якщо все добре - зберігає дані у файл.
     */
    private void processPayment() {
        // 1. Спочатку ховаємо всі старі повідомлення про помилки
        clearAllErrors();
        boolean hasError = false; // Прапорець, чи є хоч одна помилка

        // 2. Збираємо всі дані з полів вводу
        String cardNumber = binding.editCardNumber.getText().toString().trim();
        String cardMonthStr = binding.editCardMonth.getText().toString().trim();
        String cardYearStr = binding.editCardYear.getText().toString().trim();
        String cardCvc = binding.editCardCvc.getText().toString().trim();
        String cardName = binding.editCardName.getText().toString().trim();

        // Отримуємо позицію обраного елемента в спінері
        int countryPosition = binding.spinnerCountry.getSelectedItemPosition();

        // 3. --- ЕТАП 1: ПЕРВИННА ВАЛІДАЦІЯ (на порожні поля) ---
        if (TextUtils.isEmpty(cardNumber)) { showFieldError(binding.errorCardNumber, "Введіть номер карти"); hasError = true; }
        if (TextUtils.isEmpty(cardMonthStr)) { showFieldError(binding.errorCardMonth, "Введіть місяць"); hasError = true; }
        if (TextUtils.isEmpty(cardYearStr)) { showFieldError(binding.errorCardYear, "Введіть рік"); hasError = true; }
        if (TextUtils.isEmpty(cardCvc)) { showFieldError(binding.errorCardCvc, "ВВЕДІТЬ CVC"); hasError = true; }
        if (TextUtils.isEmpty(cardName)) { showFieldError(binding.errorCardName, "Введіть ім'я власника"); hasError = true; }
        // 0 - це наша підказка "Платіжна адреса", тому вона не може бути обрана
        if (countryPosition == 0) { showFieldError(binding.errorCountry, "Виберіть країну"); hasError = true; }

        // Якщо є хоч одна помилка на цьому етапі, далі не перевіряємо
        if (hasError) return;

        // 4. --- ЕТАП 2: ДЕТАЛЬНА ВАЛІДАЦІЯ (формат, дата, CVC) ---

        // Перевірка номера картки
        if (cardNumber.length() != 16 || !TextUtils.isDigitsOnly(cardNumber)) {
            showFieldError(binding.errorCardNumber, "Неправильний номер (16 цифр)");
            hasError = true;
        }

        // Перевірка CVC
        if (cardCvc.length() != 3 || !TextUtils.isDigitsOnly(cardCvc)) {
            showFieldError(binding.errorCardCvc, "3 цифри");
            hasError = true;
        }

        // Перевірка імені
        if (cardName.matches(".*\\d.*")) {
            showFieldError(binding.errorCardName, "Ім'я не повинно містити цифр");
            hasError = true;
        }

        // Перевірка дати (місяць + рік)
        int month = -1;
        try {
            month = Integer.parseInt(cardMonthStr); // "05" -> 5
            if (month < 1 || month > 12) {
                showFieldError(binding.errorCardMonth, "01-12");
                hasError = true;
            }
        } catch (NumberFormatException e) {
            // Спрацює, якщо ввели не число (напр. "abc")
            showFieldError(binding.errorCardMonth, "Число!");
            hasError = true;
        }

        int year = -1;
        int currentYear = Calendar.getInstance().get(Calendar.YEAR); // 2025
        int currentYearShort = currentYear % 100; // 25
        int currentMonth = Calendar.getInstance().get(Calendar.MONTH) + 1; // +1 бо місяці 0-11

        try {
            year = Integer.parseInt(cardYearStr); // "26" -> 26
            // Дозволяємо 5 років назад і 5 років вперед
            int minValidYearShort = (currentYear - 5) % 100; // 20
            int maxValidYearShort = (currentYear + 5) % 100; // 30

            // Проста перевірка діапазону (припускаємо, що 99 > 30 не буде)
            if (year < minValidYearShort || year > maxValidYearShort) {
                String errorMsg = String.format("%02d-%02d", minValidYearShort, maxValidYearShort); // "20-30"
                showFieldError(binding.errorCardYear, errorMsg); hasError = true;
            }
            // Якщо рік = поточний, перевіряємо місяць
            else if (year == currentYearShort && month != -1 && month < currentMonth) {
                showFieldError(binding.errorCardMonth, "Минув");
                showFieldError(binding.errorCardYear, "Минув");
                hasError = true;
            }
        } catch (NumberFormatException e) {
            showFieldError(binding.errorCardYear, "Число!");
            hasError = true;
        }

        // 5. ФІНАЛ: Якщо після всіх перевірок помилок немає...
        if (hasError) return;

        // --- УСПІХ! ---
        Toast.makeText(this, "Покупка успішна!", Toast.LENGTH_LONG).show();

        // 6. Форматуємо рядок для запису у файл
        String dataToSave = String.format("| %-20s | %-20s |\n", cardName, cardNumber);

        // Якщо це перший запис у файл...
        if (!headerWritten) {
            // ...тоді додаємо заголовок таблиці
            saveDataToFile(TABLE_HEADER + dataToSave);
            headerWritten = true; // І ставимо прапорець, що заголовок вже є
        } else {
            // ...інакше просто додаємо новий рядок
            saveDataToFile(dataToSave);
        }
    }

    // --- Допоміжні функції ---

    /**
     * Допоміжна функція: показує помилку під полем вводу.
     * @param errorTextView Поле (TextView), де треба показати помилку
     * @param message Текст помилки
     */
    private void showFieldError(TextView errorTextView, String message) {
        if (errorTextView != null) {
            errorTextView.setText(message);
            errorTextView.setVisibility(View.VISIBLE);
        }
    }

    /**
     * Допоміжна функція: ховає всі повідомлення про помилки.
     * (Викликається на початку processPayment)
     */
    private void clearAllErrors() {
        binding.errorCardNumber.setVisibility(View.GONE);
        binding.errorCardMonth.setVisibility(View.GONE);
        binding.errorCardYear.setVisibility(View.GONE);
        binding.errorCardCvc.setVisibility(View.GONE);
        binding.errorCardName.setVisibility(View.GONE);
        binding.errorCountry.setVisibility(View.GONE);
    }

    /**
     * Перевіряє, чи існує файл card_data.txt і чи містить він заголовок.
     * @return true, якщо файл існує і має заголовок, інакше false
     */
    private boolean checkHeaderExists() {
        FileInputStream fis = null;
        try {
            // Спробуємо відкрити файл
            fis = openFileInput(FILE_NAME);
            // Читаємо перший рядок
            InputStreamReader isr = new InputStreamReader(fis);
            BufferedReader br = new BufferedReader(isr);
            String firstLine = br.readLine();
            br.close();
            // Перевіряємо, чи це наш заголовок
            return firstLine != null && firstLine.startsWith("| Ім'я власника");
        } catch (IOException e) {
            // Файлу не існує або помилка читання
            return false;
        } finally {
            if (fis != null) {
                try {
                    fis.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * Зберігає (додає) рядок даних у файл у внутрішній пам'яті додатка.
     * @param data Рядок для збереження
     */
    private void saveDataToFile(String data) {
        FileOutputStream fos = null;
        try {
            // Відкриваємо файл в режимі APPEND (додавання в кінець)
            fos = openFileOutput(FILE_NAME, Context.MODE_APPEND);
            // Записуємо дані (у вигляді байтів)
            fos.write(data.getBytes());
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Помилка збереження файлу!", Toast.LENGTH_SHORT).show();
        } finally {
            // **Важливо**: Завжди закриваємо потік, навіть якщо була помилка
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }
}