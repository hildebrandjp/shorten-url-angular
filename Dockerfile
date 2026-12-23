FROM node:22-bookworm-slim AS build
WORKDIR /app
COPY package.json yarn.lock ./
RUN yarn install --frozen-lockfile --non-interactive
COPY . .
RUN NG_BUILD_MAX_WORKERS=2 npm run build -- --configuration production

FROM nginx:1.30-alpine
COPY docker/nginx.conf /etc/nginx/nginx.conf
COPY --from=build /app/dist/shortening-service/ /srv/www/
USER nginx
RUN nginx -t
EXPOSE 8080
ENTRYPOINT ["nginx", "-g", "daemon off;"]
