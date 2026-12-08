# Opiekacz Player

Wstępny klient Android dla serwera Navidrome. Projekt używa Kotlin, Jetpack Compose i Media3.

## Uruchomienie

Otwórz katalog `android-app` w Android Studio z Android SDK 36 i JDK 17, zsynchronizuj Gradle i uruchom konfigurację `app` na urządzeniu z Androidem 8.0 lub nowszym.

W ekranie połączenia wpisz bazowy adres serwera (bez `/rest`) i klucz API utworzony w Navidrome w menu użytkownika **Players & API keys**. Klucz jest przechowywany zaszyfrowany kluczem z Android Keystore. HTTPS jest zalecany; dla domowych serwerów HTTP aplikacja wyświetla ostrzeżenie, ponieważ taki transport nie szyfruje klucza.

## Funkcje MVP

- Ostatnio dodane albumy w układzie kafelkowym, lista utworów z albumu i wyszukiwanie utworów.
- Odtwarzanie kolejki przez Media3 z kontrolkami systemowymi i odtwarzaniem w tle.
- Tryby odtwarzania losowego i Smart Shuffle, które układa utwory według różnorodności wykonawców i albumów oraz podobieństwa BPM.
- Ustawienia odtwarzania: można wyłączyć inteligentne przejścia lub zmienić ich długość mnożnikiem 0,5×–1,5×.
- Smart Shuffle może opcjonalnie dołączać losowe propozycje z biblioteki Navidrome.
- Adaptacyjne, równomocowe crossfade: aplikacja przygotowuje następny utwór, a długość nakładania dobiera na podstawie BPM utworów. Gdy BPM brakuje, bazowe przejście wynosi 4,5 s.

Przejście jest adaptacyjne względem BPM zwracanych przez Navidrome; nie analizuje jeszcze sygnału audio ani tonacji. Interfejs i ustawienia są pierwszym szkicem do dalszego dopracowania według Twoich preferencji.

## API Navidrome

Klient używa kompatybilnego API Subsonic (`/rest/*.view`, JSON, wersja 1.16.1) i uwierzytelniania kluczem API. Serwer Navidrome nie powinien otrzymywać równocześnie `apiKey` i parametrów `u`, `p`, `t` lub `s`.
