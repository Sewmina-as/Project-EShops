-- Indexes for the access paths the application uses.

CREATE INDEX idx_products_category          ON products (category_id);
CREATE INDEX idx_products_store             ON products (store_id) WHERE store_id IS NOT NULL;
CREATE INDEX idx_products_public            ON products (active, featured);
CREATE INDEX idx_products_popular           ON products (sold_count DESC);
CREATE INDEX idx_products_newest            ON products (created_at DESC, id DESC);

CREATE INDEX idx_orders_user_created        ON orders (user_id, created_at DESC);
CREATE INDEX idx_orders_status_created      ON orders (status, created_at);
CREATE INDEX idx_order_items_order          ON order_items (order_id, line_no);
CREATE INDEX idx_order_items_product        ON order_items (product_id);
CREATE INDEX idx_shipments_order            ON shipments (order_id, position);
CREATE INDEX idx_shipments_store            ON shipments (store_id) WHERE store_id IS NOT NULL;
CREATE INDEX idx_status_history_order       ON status_history (order_id, id);

CREATE INDEX idx_payments_order             ON payments (order_id, created_at DESC);
CREATE INDEX idx_payments_status            ON payments (status, created_at DESC);

CREATE INDEX idx_reviews_product            ON reviews (product_id, created_at DESC);
CREATE INDEX idx_reviews_user               ON reviews (user_id, created_at DESC);

CREATE INDEX idx_refresh_tokens_user        ON refresh_tokens (user_id);
CREATE INDEX idx_refresh_tokens_family      ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expiry      ON refresh_tokens (expires_at);
CREATE INDEX idx_idempotency_created        ON idempotency_keys (created_at);

CREATE UNIQUE INDEX uq_newsletter_confirm_token     ON newsletter_subscribers (confirm_token_hash)     WHERE confirm_token_hash IS NOT NULL;
CREATE UNIQUE INDEX uq_newsletter_unsubscribe_token ON newsletter_subscribers (unsubscribe_token_hash) WHERE unsubscribe_token_hash IS NOT NULL;
CREATE INDEX idx_newsletter_status_created          ON newsletter_subscribers (status, created_at DESC);
CREATE INDEX idx_stores_status_created              ON stores (status, created_at DESC);
