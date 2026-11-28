@echo off
REM Usage : set R=R-XXXXXXXX  puis  releves\hotel-resa.bat
set H=http://localhost:8101/api/v1
echo === lecture + ETag
curl.exe -i -u AG-01:demo-secret-01 "%H%/reservations/%R%"
echo === A5 : 403 une autre agence ne voit pas cette reservation
curl.exe -i -u AG-02:demo-secret-02 "%H%/reservations/%R%"
echo === A5 : 428 PUT sans If-Match
curl.exe -i -u AG-01:demo-secret-01 -X PUT -H "Content-Type: application/json" -d @releves\modification.json "%H%/reservations/%R%"
echo === A5 : 412 If-Match perime
curl.exe -i -u AG-01:demo-secret-01 -X PUT -H "Content-Type: application/json" -H "If-Match: \"99\"" -d @releves\modification.json "%H%/reservations/%R%"
echo === A5 : 200 PUT avec le bon ETag (\"1\" si jamais modifiee)
curl.exe -i -u AG-01:demo-secret-01 -X PUT -H "Content-Type: application/json" -H "If-Match: \"1\"" -d @releves\modification.json "%H%/reservations/%R%"
echo === A5 : 204 annulation logique
curl.exe -i -u AG-01:demo-secret-01 -X DELETE "%H%/reservations/%R%"
echo === A5 : 2e annulation -> 409
curl.exe -i -u AG-01:demo-secret-01 -X DELETE "%H%/reservations/%R%"
echo === l'offre est de nouveau disponible
curl.exe -i "%H%/offres/O-1001"
