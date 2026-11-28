@echo off
REM Relevés sur l'AGENCE AG-01 (port 8201) ; hôtels soleil:8101 et mer:8102 lancés.
set A=http://localhost:8201/api/v1
echo === A7 : offres agregees, marge appliquee, ids composes, pas de prix de base
curl.exe -i "%A%/offres?personnes=2"
echo === A6 : avec config\agence-AG-01-avec-pannes.properties -> partiel:true + incidents (LENT, INJOIGNABLE)
echo === A7 : reservation via l'agence (cle propagee jusqu'a l'hotel)
curl.exe -i -X POST -H "Content-Type: application/json" -H "Idempotency-Key: AG-K1" -d "{\"offreId\":\"soleil:O-1001\",\"client\":{\"nom\":\"Ada\",\"courriel\":\"ada@example.org\"},\"personnes\":2}" "%A%/reservations"
echo === meme cle -> rejeu
curl.exe -i -X POST -H "Content-Type: application/json" -H "Idempotency-Key: AG-K1" -d "{\"offreId\":\"soleil:O-1001\",\"client\":{\"nom\":\"Ada\",\"courriel\":\"ada@example.org\"},\"personnes\":2}" "%A%/reservations"
