@echo off
REM Bonus B2 : prouver que les reservations survivent a l'arret de l'application ET de la base.
REM Prerequis : MySQL demarre, variables HOTEL_DB_USER / HOTEL_DB_PASSWORD definies, hotel lance avec
REM   mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
set H=http://localhost:8101/api/v1
echo === 1. creer une reservation (cle PERSIST-1)
curl.exe -i -u AG-01:demo-secret-01 -X POST -H "Content-Type: application/json" -H "Idempotency-Key: PERSIST-1" -d @releves\reservation.json "%H%/reservations"
echo.
echo ==> notez l'identifiant R-XXXXXXXX
echo ==> 2. ARRETEZ l'hotel (Ctrl+C) puis ARRETEZ MySQL (service ou "docker stop mysql-tp3")
echo ==> 3. REDEMARREZ MySQL puis l'hotel ; le journal doit dire "Base deja peuplee : ... 1 reservation(s)"
echo ==> 4. puis : set R=R-XXXXXXXX  et relancez la ligne ci-dessous
echo curl.exe -i -u AG-01:demo-secret-01 "%H%/reservations/%%R%%"
echo ==> 5. preuve cote base :
echo mysql -u %%HOTEL_DB_USER%% -p hotel_soleil -e "select id, statut, agence_id, cle_idempotence from reservation;"
