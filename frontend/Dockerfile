FROM node:22-alpine AS build
WORKDIR /shop
COPY package*.json ./
RUN npm ci
COPY . .
ENV KADEVIA_STANDALONE=1 NEXT_TELEMETRY_DISABLED=1
RUN npm run build

FROM node:22-alpine
WORKDIR /shop
ENV NODE_ENV=production NEXT_TELEMETRY_DISABLED=1 HOSTNAME=0.0.0.0 PORT=3000
COPY --from=build --chown=node:node /shop/.next/standalone ./
COPY --from=build --chown=node:node /shop/.next/static ./.next/static
COPY --from=build --chown=node:node /shop/public ./public
USER node
EXPOSE 3000
CMD ["node","server.js"]
