
FROM nginx:stable-alpine-slim

COPY nginx.conf /etc/nginx/conf.d/default.conf

COPY index.html styles.css app.js /usr/share/nginx/html/

RUN apk update && apk upgrade --no-cache

EXPOSE 80

