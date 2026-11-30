# ShopMicro - 3-tier microservices e-commerce app

Tier 1: frontend (HTML/JS on Nginx, also reverse proxy)
Tier 2: product-service (8081) and order-service (8082), Java 17 + Spring Boot 3
Tier 3: MySQL 8 (one database per service: productdb, orderdb)

## Run
    docker compose up --build
    open http://localhost:8080

## Features
Storefront with search, category filter, price filter, sorting, pagination, product detail,
cart (kept in the browser), checkout form, order history by email.
Orders reserve stock atomically in product-service; if any line fails, earlier reservations
are released (compensation). Shipping: free above Rs 999, otherwise Rs 49.

## API
    GET  /api/products?category=&q=&minPrice=&maxPrice=&sort=&page=&size=
    GET  /api/products/categories
    GET  /api/products/{id}
    POST /api/products/{id}/reserve   {"quantity":2}   (internal, 409 if no stock)
    POST /api/products/{id}/release   {"quantity":2}   (internal, compensation)
    POST /api/orders                  {customerName,email,phone,address,city,pincode,paymentMethod,items:[{productId,quantity}]}
    GET  /api/orders?email=you@example.com
    GET  /api/orders/{id}

## Product photos
By default products render as styled icon tiles. To use real photos, drop files in frontend/images/
and set image_url in db/init.sql to /images/<file>.jpg.

Health and metrics: /actuator/health and /actuator/prometheus on each service.

## DevOps work to add (this is your project)
1. GitHub Actions: build, test, SonarQube, Trivy, push image tagged with commit SHA
2. Terraform: VPC + EKS + ECR (+ RDS MySQL for production)
3. Kubernetes manifests/Helm: Deployments, Services, Ingress, HPA, Secrets
4. ArgoCD GitOps deployment
5. Prometheus + Grafana + Alertmanager

## Product data
The catalogue (60+ products, 10 categories, INR prices) lives in `db/init.sql`.
MySQL runs init scripts only on first start of an empty volume. After editing it, reset with:
    docker compose down -v && docker compose up --build
