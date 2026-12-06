<<<<<<< HEAD

FROM nginx:stable-alpine-slim
=======
FROM nginx:1.27-alpine
>>>>>>> 9275561 ( updated the values for application)

COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY index.html /usr/share/nginx/html/index.html

<<<<<<< HEAD
COPY index.html styles.css app.js /usr/share/nginx/html/

RUN apk update && apk upgrade --no-cache

EXPOSE 80
=======
EXPOSE 8080
>>>>>>> 9275561 ( updated the values for application)

USER 101:101
