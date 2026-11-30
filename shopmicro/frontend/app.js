const API = '/api';
const FREE_SHIP = 999, SHIP_FEE = 49;
const state = { page: 0, size: 12, category: '', q: '', sort: 'featured', min: '', max: '' };
let cart = JSON.parse(localStorage.getItem('cart') || '[]');
const cache = {};
const $ = s => document.querySelector(s);

const inr = n => '₹' + Number(n).toLocaleString('en-IN', { maximumFractionDigits: 0 });
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/* ---------- visuals (emoji tiles; real photos used if image_url is not a placeholder) ---------- */
const CAT = {
  'Mobiles & Tablets': ['📱', 'linear-gradient(135deg,#dbeafe,#a5b4fc)'],
  'Computers & Laptops': ['💻', 'linear-gradient(135deg,#e0e7ff,#93c5fd)'],
  'Accessories': ['🎧', 'linear-gradient(135deg,#fce7f3,#f9a8d4)'],
  'Electronics': ['📺', 'linear-gradient(135deg,#cffafe,#67e8f9)'],
  'Home Appliances': ['🏠', 'linear-gradient(135deg,#dcfce7,#86efac)'],
  'Kitchen': ['🍳', 'linear-gradient(135deg,#ffedd5,#fdba74)'],
  'Fashion': ['👕', 'linear-gradient(135deg,#fae8ff,#d8b4fe)'],
  'Sports & Fitness': ['🏏', 'linear-gradient(135deg,#fef9c3,#fde047)'],
  'Books': ['📚', 'linear-gradient(135deg,#fef3c7,#fcd34d)'],
  'Beauty & Personal Care': ['💄', 'linear-gradient(135deg,#ffe4e6,#fda4af)']
};
const ICONS = [[/tablet/i, '📱'], [/phone/i, '📱'], [/laptop|ultrabook/i, '💻'], [/desktop/i, '🖥️'], [/monitor|tv/i, '🖥️'], [/router/i, '📶'],
  [/ssd/i, '💾'], [/keyboard/i, '⌨️'], [/mouse/i, '🖱️'], [/headphone/i, '🎧'], [/earbud/i, '🎧'], [/watch|band/i, '⌚'], [/speaker|soundbar/i, '🔊'],
  [/charger|power bank/i, '🔌'], [/backpack/i, '🎒'], [/webcam|camera/i, '📷'], [/console/i, '🎮'], [/coffee/i, '☕'], [/fryer/i, '🍟'],
  [/vacuum/i, '🧹'], [/\bAC\b/, '❄️'], [/washing/i, '🧺'], [/microwave/i, '🍲'], [/purifier|bottle/i, '💧'], [/fan/i, '🌀'], [/mixer/i, '🥤'],
  [/kettle/i, '🫖'], [/cookware|cooker/i, '🍳'], [/lunch/i, '🍱'], [/shoe/i, '👟'], [/t-shirt|shirt|sweatshirt/i, '👕'], [/jeans/i, '👖'],
  [/wallet/i, '👛'], [/sunglass/i, '🕶️'], [/yoga/i, '🧘'], [/dumbbell/i, '🏋️'], [/cricket/i, '🏏'], [/badminton/i, '🏸'], [/clean code|handbook|habits|data-intensive/i, '📘'],
  [/trimmer/i, '🪒'], [/dryer/i, '💨'], [/serum/i, '🧴'], [/toothbrush/i, '🪥']];
const iconFor = p => (ICONS.find(([re]) => re.test(p.name)) || [])[1] || (CAT[p.category] || [])[0] || '🛍️';
const gradFor = p => (CAT[p.category] || [, 'linear-gradient(135deg,#e5e7eb,#d1d5db)'])[1];
const hasPhoto = p => p.imageUrl && !/placehold\.co/.test(p.imageUrl);
const tile = (p, big, extra = '') => `<div class="tile ${big ? 'big' : ''}" style="background:${gradFor(p)}" ${extra}>
  ${hasPhoto(p) ? `<img src="${esc(p.imageUrl)}" alt="${esc(p.name)}" loading="lazy">` : `<span>${iconFor(p)}</span>`}${extra.includes('data-off') ? '' : ''}</div>`;

/* deterministic sample data so the UI looks like a real store */
const mrpOf = p => Math.ceil(p.price * (1.1 + (p.id * 7 % 30) / 100) / 10) * 10;
const offOf = p => Math.round((1 - p.price / mrpOf(p)) * 100);
const ratingOf = p => (3.7 + (p.id * 13 % 13) / 10).toFixed(1);
const reviewsOf = p => 40 + (p.id * 977 % 4800);
const stars = p => { const r = Math.round(ratingOf(p)); return '★'.repeat(r) + '☆'.repeat(5 - r); };

/* ---------- catalogue ---------- */
async function loadCategories() {
  try {
    const cats = await (await fetch(`${API}/products/categories`)).json();
    $('#chips').innerHTML = `<button class="chip" data-cat="">All</button>` +
      cats.map(c => `<button class="chip" data-cat="${esc(c.name)}">${(CAT[c.name] || ['🛍️'])[0]} ${esc(c.name)}</button>`).join('');
    $('#catSelect').innerHTML = `<option value="">All</option>` + cats.map(c => `<option>${esc(c.name)}</option>`).join('');
    markChip();
  } catch (e) { /* products grid will show the error */ }
}
const markChip = () => {
  document.querySelectorAll('.chip').forEach(c => c.classList.toggle('active', c.dataset.cat === state.category));
  $('#catSelect').value = state.category;
};

async function loadProducts(page = 0) {
  state.page = page;
  $('#grid').innerHTML = '<div class="skel"></div>'.repeat(8);
  const p = new URLSearchParams({ page, size: state.size, sort: state.sort });
  if (state.category) p.set('category', state.category);
  if (state.q) p.set('q', state.q);
  if (state.min) p.set('minPrice', state.min);
  if (state.max) p.set('maxPrice', state.max);
  try {
    const r = await fetch(`${API}/products?${p}`);
    if (!r.ok) throw new Error();
    const d = await r.json();
    d.content.forEach(x => cache[x.id] = x);
    $('#resultInfo').innerHTML = `<b>${d.totalElements}</b> product${d.totalElements === 1 ? '' : 's'}` +
      (state.category ? ` in <b>${esc(state.category)}</b>` : '') + (state.q ? ` for "<b>${esc(state.q)}</b>"` : '');
    $('#grid').innerHTML = d.content.length ? d.content.map(card).join('') :
      '<div class="empty"><div style="font-size:50px">🔎</div>No products match your filters.</div>';
    pager(d.page, d.totalPages);
  } catch (e) {
    $('#grid').innerHTML = '<div class="empty">Could not load products. Is the backend running?</div>';
  }
}

function card(p) {
  const off = offOf(p);
  const stock = p.stock === 0 ? '<span class="out">Out of stock</span>' : p.stock < 10 ? `<span class="low">Only ${p.stock} left</span>` : '<span class="in">In stock</span>';
  return `<div class="card">
    <div onclick="showDetail(${p.id})">${tile(p, false)}</div>
    <div class="cat">${esc(p.category)}</div>
    <div class="name" onclick="showDetail(${p.id})">${esc(p.name)}</div>
    <div class="stars">${stars(p)} <small>${ratingOf(p)} (${reviewsOf(p).toLocaleString('en-IN')})</small></div>
    <div class="price">${inr(p.price)}<span class="mrp">${inr(mrpOf(p))}</span> <small style="color:var(--green);font-size:13px">${off}% off</small></div>
    <div class="stock">${stock}</div>
    <button class="primary" ${p.stock === 0 ? 'disabled' : ''} onclick="addToCart(${p.id})">Add to cart</button>
  </div>`;
}

function pager(page, pages) {
  if (pages <= 1) { $('#pager').innerHTML = ''; return; }
  let h = `<button ${page === 0 ? 'disabled' : ''} onclick="loadProducts(${page - 1})">‹ Prev</button>`;
  for (let i = 0; i < pages; i++) h += `<button class="${i === page ? 'active' : ''}" onclick="loadProducts(${i})">${i + 1}</button>`;
  h += `<button ${page >= pages - 1 ? 'disabled' : ''} onclick="loadProducts(${page + 1})">Next ›</button>`;
  $('#pager').innerHTML = h;
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

/* ---------- cart ---------- */
const saveCart = () => { localStorage.setItem('cart', JSON.stringify(cart)); $('#cartCount').textContent = cart.reduce((a, i) => a + i.qty, 0); };
function addToCart(id, qty = 1, silent = false) {
  const p = cache[id]; if (!p || p.stock === 0) return;
  const it = cart.find(i => i.id === id);
  if (it) it.qty = Math.min(it.qty + qty, p.stock, 20);
  else cart.push({ id, name: p.name, price: p.price, category: p.category, imageUrl: p.imageUrl, stock: p.stock, qty: Math.min(qty, p.stock) });
  saveCart(); if (!silent) toast(`Added "${p.name}" to cart`);
}
function changeQty(id, d) {
  const it = cart.find(i => i.id === id); if (!it) return;
  it.qty += d;
  if (it.qty > Math.min(it.stock, 20)) { it.qty = Math.min(it.stock, 20); toast('Maximum available quantity reached'); }
  if (it.qty < 1) cart = cart.filter(i => i.id !== id);
  saveCart(); renderCart();
}
const removeItem = id => { cart = cart.filter(i => i.id !== id); saveCart(); renderCart(); };
const totals = () => {
  const subtotal = cart.reduce((a, i) => a + i.price * i.qty, 0);
  const shipping = subtotal === 0 || subtotal >= FREE_SHIP ? 0 : SHIP_FEE;
  return { subtotal, shipping, total: subtotal + shipping };
};

function openDrawer() { $('#overlay').classList.remove('hidden'); $('#drawer').classList.remove('hidden'); renderCart(); }
function closeAll() { ['#overlay', '#drawer', '#modal'].forEach(s => $(s).classList.add('hidden')); }
function renderCart() {
  const t = totals();
  const body = cart.length ? cart.map(i => `<div class="line">${tile(i, false)}
      <div class="info"><b>${esc(i.name)}</b>${inr(i.price)}
        <div><span class="qty"><button onclick="changeQty(${i.id},-1)">−</button><span>${i.qty}</span><button onclick="changeQty(${i.id},1)">+</button></span>
        <button class="rm" onclick="removeItem(${i.id})">Remove</button></div></div>
      <b>${inr(i.price * i.qty)}</b></div>`).join('')
    : '<div class="empty"><div style="font-size:50px">🛒</div>Your cart is empty</div>';
  const note = t.subtotal && t.shipping ? `<div class="ship-note">Add ${inr(FREE_SHIP - t.subtotal)} more for free delivery</div>`
    : t.subtotal ? '<div class="ship-note">🎉 You get free delivery</div>' : '';
  $('#drawer').innerHTML = `<div class="dhead"><h2>Your Cart (${cart.reduce((a, i) => a + i.qty, 0)})</h2><button class="x" onclick="closeAll()">✕</button></div>
    <div class="dbody">${body}</div>
    <div class="dfoot">${note}
      <div class="sum"><span>Subtotal</span><span>${inr(t.subtotal)}</span></div>
      <div class="sum"><span>Delivery</span><span>${t.shipping ? inr(t.shipping) : 'FREE'}</span></div>
      <div class="sum t"><span>Total</span><span>${inr(t.total)}</span></div>
      <button class="primary full" ${cart.length ? '' : 'disabled'} onclick="openCheckout()">Proceed to checkout</button></div>`;
}

/* ---------- modals ---------- */
function openModal(html) {
  $('#overlay').classList.remove('hidden'); $('#drawer').classList.add('hidden');
  $('#modal').innerHTML = html; $('#modal').classList.remove('hidden');
}
function showDetail(id) {
  const p = cache[id]; if (!p) return;
  openModal(`<div class="mhead"><h2>${esc(p.name)}</h2><button class="x" onclick="closeAll()">✕</button></div>
    <div class="detail"><div>${tile(p, true)}</div>
    <div><div class="cat">${esc(p.category)}</div>
      <div class="stars">${stars(p)} <small>${ratingOf(p)} · ${reviewsOf(p).toLocaleString('en-IN')} ratings</small></div>
      <div class="price">${inr(p.price)}<span class="mrp">${inr(mrpOf(p))}</span> <small style="color:var(--green);font-size:14px">${offOf(p)}% off</small></div>
      <p>${esc(p.description)}</p>
      <ul style="color:var(--muted);font-size:14px"><li>Free delivery above ₹999</li><li>7-day easy returns</li><li>Cash on delivery available</li></ul>
      <p class="stock">${p.stock === 0 ? '<span class="out">Out of stock</span>' : p.stock < 10 ? `<span class="low">Only ${p.stock} left</span>` : '<span class="in">In stock</span>'}</p>
      <button class="primary" ${p.stock === 0 ? 'disabled' : ''} onclick="addToCart(${p.id});closeAll()">Add to cart</button>
      <button class="primary" style="background:#111827;color:#fff;margin-left:8px" ${p.stock === 0 ? 'disabled' : ''} onclick="addToCart(${p.id},1,true);openCheckout()">Buy now</button>
    </div></div>`);
}

function openCheckout() {
  if (!cart.length) return;
  const t = totals(), saved = JSON.parse(localStorage.getItem('customer') || '{}');
  const v = k => esc(saved[k] || '');
  openModal(`<div class="mhead"><h2>Checkout</h2><button class="x" onclick="closeAll()">✕</button></div>
    <form id="coForm" class="checkout">
      <div><div class="form">
        <div class="full"><label>Full name</label><input name="customerName" required value="${v('customerName')}"></div>
        <div><label>Email</label><input name="email" type="email" required value="${v('email')}"></div>
        <div><label>Phone (10 digits)</label><input name="phone" required pattern="\\d{10}" value="${v('phone')}"></div>
        <div class="full"><label>Address</label><textarea name="address" rows="2" required>${v('address')}</textarea></div>
        <div><label>City</label><input name="city" required value="${v('city')}"></div>
        <div><label>Pincode</label><input name="pincode" required pattern="\\d{6}" value="${v('pincode')}"></div>
        <div class="full"><label>Payment method</label><div class="pay">
          <label><input type="radio" name="paymentMethod" value="COD" checked> Cash on delivery</label>
          <label><input type="radio" name="paymentMethod" value="UPI"> UPI</label>
          <label><input type="radio" name="paymentMethod" value="CARD"> Card</label></div>
          <small style="color:var(--muted)">Demo store: no real payment is taken.</small></div>
      </div><div id="coErr"></div></div>
      <div class="box"><b>Order summary</b>
        ${cart.map(i => `<div class="sum"><span>${esc(i.name)} × ${i.qty}</span><span>${inr(i.price * i.qty)}</span></div>`).join('')}
        <hr><div class="sum"><span>Subtotal</span><span>${inr(t.subtotal)}</span></div>
        <div class="sum"><span>Delivery</span><span>${t.shipping ? inr(t.shipping) : 'FREE'}</span></div>
        <div class="sum t"><span>Total</span><span>${inr(t.total)}</span></div>
        <button class="primary full" id="placeBtn" type="submit">Place order</button></div>
    </form>`);
  $('#coForm').addEventListener('submit', placeOrder);
}

async function placeOrder(e) {
  e.preventDefault();
  const f = Object.fromEntries(new FormData(e.target));
  const btn = $('#placeBtn'); btn.disabled = true; btn.textContent = 'Placing order...';
  try {
    const r = await fetch(`${API}/orders`, { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ ...f, items: cart.map(i => ({ productId: i.id, quantity: i.qty })) }) });
    const d = await r.json().catch(() => ({}));
    if (!r.ok) throw new Error(d.message || 'Could not place the order');
    localStorage.setItem('customer', JSON.stringify(f));
    cart = []; saveCart();
    openModal(`<div class="ok"><div class="big">✅</div><h2>Order placed!</h2>
      <p>Thank you, ${esc(d.customerName)}. Your order <b>${orderNo(d.id)}</b> is confirmed.</p>
      <p>Total paid/payable: <b>${inr(d.total)}</b> (${esc(d.paymentMethod)})</p>
      <p style="color:var(--muted)">A confirmation will be sent to ${esc(d.email)}.</p>
      <button class="primary" onclick="closeAll()">Continue shopping</button>
      <button class="link" onclick="showOrders()">View my orders</button></div>`);
    loadProducts(state.page);  // refresh stock levels
  } catch (err) {
    $('#coErr').innerHTML = `<div class="err">${esc(err.message)}</div>`;
    btn.disabled = false; btn.textContent = 'Place order';
  }
}

const orderNo = id => 'SM' + String(id).padStart(6, '0');
async function showOrders(email) {
  email = email || (JSON.parse(localStorage.getItem('customer') || '{}').email || '');
  openModal(`<div class="mhead"><h2>My Orders</h2><button class="x" onclick="closeAll()">✕</button></div>
    <form id="ordForm" class="row"><input id="ordEmail" type="email" required placeholder="Enter your email" value="${esc(email)}"><button class="primary" style="white-space:nowrap">Find orders</button></form>
    <div id="ordList"></div>`);
  $('#ordForm').addEventListener('submit', ev => { ev.preventDefault(); fetchOrders($('#ordEmail').value); });
  if (email) fetchOrders(email);
}
async function fetchOrders(email) {
  try {
    const list = await (await fetch(`${API}/orders?email=${encodeURIComponent(email)}`)).json();
    $('#ordList').innerHTML = list.length ? list.map(o => `<div class="order">
      <div class="oh"><span><b>${orderNo(o.id)}</b> · ${new Date(o.createdAt).toLocaleString('en-IN')}</span><span class="pill">${esc(o.status)}</span></div>
      ${o.items.map(i => `<div class="sum"><span>${esc(i.productName)} × ${i.quantity}</span><span>${inr(i.lineTotal)}</span></div>`).join('')}
      <div class="sum t"><span>Total (${esc(o.paymentMethod)})</span><span>${inr(o.total)}</span></div>
      <small style="color:var(--muted)">Ship to: ${esc(o.address)}, ${esc(o.city)} - ${esc(o.pincode)}</small></div>`).join('')
      : '<div class="empty">No orders found for this email.</div>';
  } catch (e) { $('#ordList').innerHTML = '<div class="empty">Could not load orders.</div>'; }
}

let tt;
function toast(msg) { const t = $('#toast'); t.textContent = msg; t.classList.remove('hidden'); clearTimeout(tt); tt = setTimeout(() => t.classList.add('hidden'), 2200); }

/* ---------- wiring ---------- */
function setCategory(c) { state.category = c; markChip(); loadProducts(0); }
$('#chips').addEventListener('click', e => { const b = e.target.closest('.chip'); if (b) setCategory(b.dataset.cat); });
$('#catSelect').addEventListener('change', e => setCategory(e.target.value));
$('#searchForm').addEventListener('submit', e => { e.preventDefault(); state.q = $('#searchInput').value.trim(); state.category = $('#catSelect').value; markChip(); loadProducts(0); });
$('#sort').addEventListener('change', e => { state.sort = e.target.value; loadProducts(0); });
$('#applyPrice').addEventListener('click', () => { state.min = $('#minP').value; state.max = $('#maxP').value; loadProducts(0); });
$('#clearAll').addEventListener('click', () => { Object.assign(state, { category: '', q: '', min: '', max: '', sort: 'featured' });
  ['#searchInput', '#minP', '#maxP'].forEach(s => $(s).value = ''); $('#sort').value = 'featured'; markChip(); loadProducts(0); });
$('#quick').innerHTML = [['Under ₹1,000', '', 1000], ['₹1,000 - ₹5,000', 1000, 5000], ['₹5,000 - ₹20,000', 5000, 20000], ['Over ₹20,000', 20000, '']]
  .map(([l, a, b]) => `<button data-a="${a}" data-b="${b}">${l}</button>`).join('');
$('#quick').addEventListener('click', e => { const b = e.target.closest('button'); if (!b) return;
  state.min = b.dataset.a; state.max = b.dataset.b; $('#minP').value = state.min; $('#maxP').value = state.max; loadProducts(0); });
$('#cartBtn').addEventListener('click', openDrawer);
$('#ordersBtn').addEventListener('click', () => showOrders());
$('#overlay').addEventListener('click', closeAll);
document.addEventListener('keydown', e => { if (e.key === 'Escape') closeAll(); });

saveCart(); loadCategories(); loadProducts(0);
