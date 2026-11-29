# Etapa de build: checagem de tipos e bundle de producao do Vite.
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

# Etapa final: o nginx serve o bundle e repassa /api para o back-end (ver nginx.conf).
FROM nginx:1.27-alpine
# A configuracao e um template, como a do gateway (ver gateway/Dockerfile e ADR 0010).
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1 \
    NGINX_ENVSUBST_FILTER="^(NGINX_LOCAL_RESOLVERS|SUFIXO_DNS)$" \
    SUFIXO_DNS=""
COPY nginx.conf /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 80
