# API Gateway (ADR 0006): nginx com a configuracao de roteamento dentro da imagem.
FROM nginx:1.27-alpine
# A configuracao e um template (ADR 0010). Na subida, o nginx exporta em NGINX_LOCAL_RESOLVERS o DNS
# do /etc/resolv.conf e substitui no template so as variaveis do filtro, sem tocar nas do nginx.
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1 \
    NGINX_ENVSUBST_FILTER="^(NGINX_LOCAL_RESOLVERS|SUFIXO_DNS)$" \
    SUFIXO_DNS=""
COPY nginx.conf /etc/nginx/templates/default.conf.template
EXPOSE 8080
