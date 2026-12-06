
FROM nginx:1.27-alpine

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY index.html /usr/share/nginx/html/index.html

COPY index.html styles.css app.js /usr/share/nginx/html/

RUN apk update && apk upgrade --no-cache

EXPOSE 80
EXPOSE 8080

USER 101:101
