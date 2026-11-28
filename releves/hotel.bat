@echo off
REM Relevés curl sur l'HOTEL (port 8101). Sous Windows : curl.exe (pas l'alias PowerShell "curl").
REM Lancer l'hôtel avant : cd hotel && mvn spring-boot:run
set H=http://localhost:8101/api/v1
set AUTH=-u AG-01:demo-secret-01

echo === A2 : liste, filtres, enveloppe
curl.exe -i "%H%/offres?ville=Montpellier&personnes=2"
echo === A2 : une offre (ETag)
curl.exe -i "%H%/offres/O-1001"
echo === A2 : photo (image/jpeg, Content-Length, ETag)
curl.exe -i -o photo.jpg "%H%/offres/O-1001/photo"
echo === A2/A3 : photo avec Accept json -> 406
curl.exe -i -H "Accept: application/json" "%H%/offres/O-1001/photo"
echo === A3 : 404 offre inconnue
curl.exe -i "%H%/offres/O-9999"
echo === A3 : 400 date mal formee
curl.exe -i "%H%/offres?du=pas-une-date"
echo === A3 : 405 + Allow
curl.exe -i -X DELETE "%H%/offres/O-1001"
echo === A5 : 401 sans identifiants
curl.exe -i -X POST -H "Content-Type: application/json" -d @releves\reservation.json "%H%/reservations"
echo === A5 : 401 mauvais secret
curl.exe -i -u AG-01:faux -X POST -H "Content-Type: application/json" -d @releves\reservation.json "%H%/reservations"
echo === A3 : 415 mauvais Content-Type
curl.exe -i %AUTH% -X POST -H "Content-Type: text/plain" -d "x" "%H%/reservations"
echo === A3 : 422 corps invalide
curl.exe -i %AUTH% -X POST -H "Content-Type: application/json" -d @releves\reservation-invalide.json "%H%/reservations"
echo === A5 : 201 + Location (cle K1)
curl.exe -i %AUTH% -X POST -H "Content-Type: application/json" -H "Idempotency-Key: K1" -d @releves\reservation.json "%H%/reservations"
echo === A5 : MEME cle K1 -> 200 rejeu, pas de doublon
curl.exe -i %AUTH% -X POST -H "Content-Type: application/json" -H "Idempotency-Key: K1" -d @releves\reservation.json "%H%/reservations"
echo === A5 : meme cle, corps different -> 422
curl.exe -i %AUTH% -X POST -H "Content-Type: application/json" -H "Idempotency-Key: K1" -d @releves\reservation-autre.json "%H%/reservations"
echo === A5 : offre deja prise, autre cle -> 409
curl.exe -i %AUTH% -X POST -H "Content-Type: application/json" -H "Idempotency-Key: K2" -d @releves\reservation.json "%H%/reservations"
echo.
echo Reperez l'identifiant R-XXXXXXXX dans la reponse 201, puis : set R=R-XXXXXXXX et lancez releves\hotel-resa.bat
