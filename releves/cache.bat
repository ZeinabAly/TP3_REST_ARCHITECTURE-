@echo off
REM Bonus D : 200 puis 304 sur la MEME ressource, et mesure de l'economie. Hotel lance sur 8101.
set U=http://localhost:8101/api/v1/offres/O-1001
echo === D1 : lecture simple -> 200, avec ETag et Cache-Control
curl.exe -i "%U%"
echo.
echo === D1 : meme lecture AVEC la condition -> 304, plus de corps  (remplacez "1" par l'ETag lu ci-dessus)
curl.exe -i -H "If-None-Match: \"1\"" "%U%"
echo.
echo === D1 : la photo : Cache-Control public, max-age=86400 + ETag
curl.exe -i -o NUL "%U%/photo"
echo === D2 : mesure PHOTO : octets recus et temps, sans condition puis avec condition
echo --- sans condition :
curl.exe -s -o NUL -w "code=%%{http_code} octets=%%{size_download} temps=%%{time_total}s\n" "%U%/photo"
echo --- avec If-None-Match (copiez l'ETag de la photo ci-dessus a la place de ETAG_PHOTO) :
curl.exe -s -o NUL -w "code=%%{http_code} octets=%%{size_download} temps=%%{time_total}s\n" -H "If-None-Match: ETAG_PHOTO" "%U%/photo"
echo === D2 : mesure OFFRE JSON
curl.exe -s -o NUL -w "code=%%{http_code} octets=%%{size_download} temps=%%{time_total}s\n" "%U%"
curl.exe -s -o NUL -w "code=%%{http_code} octets=%%{size_download} temps=%%{time_total}s\n" -H "If-None-Match: \"1\"" "%U%"
echo === D2 : repetez 20 fois pour lisser le temps (temps total de 20 lectures) :
echo for /L %%i in (1,1,20) do @curl.exe -s -o NUL -w "%%{time_total}\n" "%U%/photo"
