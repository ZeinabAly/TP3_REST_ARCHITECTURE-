@echo off
REM Bonus C : la description OpenAPI est engendree depuis le code. Hotel sur 8101, agence sur 8201.
echo === C1 : description JSON (hotel)
curl.exe -i http://localhost:8101/v3/api-docs
echo === C1 : interface de consultation : ouvrez dans un navigateur
echo     http://localhost:8101/swagger-ui.html      http://localhost:8201/swagger-ui.html
echo.
echo === C2 : verifier TROIS points d'acces contre le comportement REEL (exemples) :
echo --- 1. GET /offres/{id} : doc = 200, 304, 404. Reel :
curl.exe -s -o NUL -w "200? %%{http_code}\n" http://localhost:8101/api/v1/offres/O-1001
curl.exe -s -o NUL -w "304? %%{http_code}\n" -H "If-None-Match: \"1\"" http://localhost:8101/api/v1/offres/O-1001
curl.exe -s -o NUL -w "404? %%{http_code}\n" http://localhost:8101/api/v1/offres/O-9999
echo --- 2. GET /offres/{id}/photo : doc = 200, 304, 404, 406. Reel (406 attendu) :
curl.exe -s -o NUL -w "406? %%{http_code}\n" -H "Accept: application/json" http://localhost:8101/api/v1/offres/O-1001/photo
echo --- 3. PUT /reservations/{id} : doc = 428 sans If-Match. Reel (remplacez R-XXXXXXXX) :
curl.exe -s -o NUL -w "428? %%{http_code}\n" -u AG-01:demo-secret-01 -X PUT -H "Content-Type: application/json" -d @releves\modification.json http://localhost:8101/api/v1/reservations/R-XXXXXXXX
echo === Notez toute difference entre la doc et le reel : c'est exactement ce que demande C2.
