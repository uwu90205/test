package com.example.lab4_v2;

import androidx.appcompat.app.AppCompatActivity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ListView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class CardListActivity extends AppCompatActivity {

    private static final String FILE_NAME = "card_data.txt"; // Наш файл
    ListView listView;
    List<CardItem> cardList;
    CardAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_card_list);

        listView = findViewById(R.id.listView_cards);
        cardList = new ArrayList<>();

        // Завантажуємо дані з файлу
        loadCardData();

        // Створюємо та встановлюємо наш кастомний адаптер
        adapter = new CardAdapter(this, cardList);
        listView.setAdapter(adapter);

        // Обробник натискання на елемент списку
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                // Отримуємо вибраний об'єкт CardItem
                CardItem selectedCard = cardList.get(position);

                // Створюємо Інтент для повернення результату
                Intent resultIntent = new Intent();
                // Кладемо в нього ПОВНИЙ номер картки (немаскований)
                resultIntent.putExtra("selectedCardNumber", selectedCard.getCardNumber());

                // Встановлюємо результат OK та Інтент
                setResult(Activity.RESULT_OK, resultIntent);

                // Закриваємо це вікно
                finish();
            }
        });
    }

    /**
     * Читає файл card_data.txt і заповнює cardList
     */
    private void loadCardData() {
        FileInputStream fis = null;
        try {
            fis = openFileInput(FILE_NAME);
            InputStreamReader isr = new InputStreamReader(fis);
            BufferedReader br = new BufferedReader(isr);

            String line;
            int lineCount = 0;
            while ((line = br.readLine()) != null) {
                lineCount++;
                // Пропускаємо перші два рядки (Заголовок та роздільник "----")
                if (lineCount <= 2) {
                    continue;
                }

                // Парсимо (розбираємо) рядок таблиці
                // | Ім'я (20) | Номер (20) |
                // Індекси з урахуванням "| "
                try {
                    String name = line.substring(2, 22).trim();
                    String number = line.substring(25, 45).trim();

                    if (!name.isEmpty() && !number.isEmpty()) {
                        cardList.add(new CardItem(name, number));
                    }
                } catch (StringIndexOutOfBoundsException e) {
                    // Ігноруємо рядки, які не відповідають формату
                    e.printStackTrace();
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
            Toast.makeText(this, "Помилка читання файлу карток", Toast.LENGTH_SHORT).show();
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
}