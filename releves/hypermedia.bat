@echo off
REM Bonus E : les liens dependent de l'etat. Prerequis : 2 hotels + agence AG-01 lances.
set A=http://localhost:8201/api/v1
echo === E1 : reservation CONFIRMEE : liens "modifier" et "annuler" presents
curl.exe -s -X POST -H "Content-Type: application/json" -H "Idempotency-Key: HM-1" -d "{\"offreId\":\"soleil:O-1002\",\"client\":{\"nom\":\"Ada\",\"courriel\":\"ada@example.org\"},\"personnes\":2}" "%A%/reservations"
echo.
echo ==> notez l'id (ex. soleil:R-XXXX) : set R=soleil:R-XXXX
echo === annulation
curl.exe -i -X DELETE "%A%/reservations/%R%"
echo === E1 : MEME reservation, ANNULEE : les liens "modifier" et "annuler" ont DISPARU
curl.exe -s "%A%/reservations/%R%"
echo.
echo === E2 : le client qui SUIT les liens : le comparateur (choix 3 : "Actions possibles", choix 4/5 : suivent le lien
echo     au lieu de construire l'URI). Interface graphique : boutons Modifier/Annuler actifs selon les liens.
