// ===== RigLab Admin Dashboard (admin.html) =====
const API = '/api';

// ---- Utility ----
function toast(message, type = 'success') {
    const container = document.getElementById('toast-container');
    const el = document.createElement('div');
    el.className = `toast toast-${type}`;
    el.textContent = message;
    container.appendChild(el);
    setTimeout(() => el.remove(), 3000);
}

async function apiFetch(path, options = {}) {
    const res = await fetch(API + path, {
        credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json', ...options.headers },
        ...options,
    });
    if (res.status === 204) return null;
    if (res.status === 401 || res.status === 403) {
        window.location.href = '/pages/login.html?next=' + encodeURIComponent('/pages/admin.html');
        return;
    }
    const data = await res.json();
    if (!res.ok) {
        const msg = data.message || (data.errors ? Object.values(data.errors).join(', ') : 'Request failed');
        throw new Error(msg);
    }
    return data;
}

function formatPrice(price) {
    return price != null ? `${price.toFixed(2)} €` : '—';
}

function esc(str) {
    const el = document.createElement('span');
    el.textContent = str;
    return el.innerHTML;
}

// ---- State ----
let currentType = '';
let currentSearch = '';
let currentPage = 0;
const PAGE_SIZE = 15;

// ---- Modal helpers ----
function openModal(id) { document.getElementById(id).classList.remove('hidden'); }
function closeModal(id) { document.getElementById(id).classList.add('hidden'); }

document.querySelectorAll('[data-close]').forEach(btn => {
    btn.addEventListener('click', () => closeModal(btn.dataset.close));
});
document.querySelectorAll('.modal-overlay').forEach(overlay => {
    overlay.addEventListener('click', (e) => { if (e.target === overlay) closeModal(overlay.id); });
});

// ---- Load components ----
async function loadComponents() {
    const tbody = document.getElementById('admin-tbody');
    tbody.innerHTML = '<tr><td colspan="7" class="admin-loading"><div class="spinner"></div> Loading...</td></tr>';

    try {
        const params = new URLSearchParams({
            page: currentPage,
            size: PAGE_SIZE,
            sortBy: 'name',
            sortDir: 'asc',
        });
        if (currentType) params.set('type', currentType);
        if (currentSearch) params.set('name', currentSearch);

        const data = await apiFetch(`/components/paged?${params}`);
        renderTable(data.content || []);
        renderPagination(data);

        const total = (data.page || data).totalElements || 0;
        document.getElementById('admin-count').textContent = `${total} component(s)`;
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="7" class="admin-loading">Error: ${err.message}</td></tr>`;
    }
}

function renderTable(components) {
    const tbody = document.getElementById('admin-tbody');
    if (!components.length) {
        tbody.innerHTML = '<tr><td colspan="7" class="admin-loading">No components found.</td></tr>';
        return;
    }

    tbody.innerHTML = components.map(c => `
        <tr>
            <td>
                ${c.imageUrl
                    ? `<img class="admin-thumb" src="${esc(c.imageUrl)}" alt="" onerror="this.outerHTML='<span class=\\'admin-thumb-placeholder\\'><i data-lucide=\\'image-off\\'></i></span>'">`
                    : '<span class="admin-thumb-placeholder"><i data-lucide="image-off"></i></span>'
                }
            </td>
            <td><strong>${esc(c.name)}</strong></td>
            <td>${esc(c.brand)}</td>
            <td><span class="card-type" data-type="${c.type}">${c.type}</span></td>
            <td class="admin-price">${formatPrice(c.price)}</td>
            <td>${c.powerConsumption ? c.powerConsumption + 'W' : '—'}</td>
            <td class="admin-actions">
                <button class="btn btn-secondary btn-sm" onclick="editComponent(${c.id})">
                    <i data-lucide="pencil"></i><span>Edit</span>
                </button>
                <button class="btn btn-danger btn-sm" onclick="deleteComponent(${c.id})">
                    <i data-lucide="trash-2"></i><span>Delete</span>
                </button>
            </td>
        </tr>
    `).join('');
    if (window.RigLab && window.RigLab.icons) window.RigLab.icons();
}

function renderPagination(pageData) {
    const container = document.getElementById('admin-pagination');
    const pg = pageData.page || pageData;
    const totalPages = pg.totalPages;
    const isFirst = pageData.first !== undefined ? pageData.first : (currentPage === 0);
    const isLast = pageData.last !== undefined ? pageData.last : (currentPage >= totalPages - 1);

    if (totalPages <= 1) { container.innerHTML = ''; return; }

    let html = '';
    html += `<button class="page-btn" ${isFirst ? 'disabled' : ''} onclick="goToPage(${currentPage - 1})">&laquo; Prev</button>`;

    const start = Math.max(0, currentPage - 2);
    const end = Math.min(totalPages - 1, currentPage + 2);

    if (start > 0) {
        html += `<button class="page-btn" onclick="goToPage(0)">1</button>`;
        if (start > 1) html += `<span class="page-info">...</span>`;
    }
    for (let i = start; i <= end; i++) {
        html += `<button class="page-btn ${i === currentPage ? 'active' : ''}" onclick="goToPage(${i})">${i + 1}</button>`;
    }
    if (end < totalPages - 1) {
        if (end < totalPages - 2) html += `<span class="page-info">...</span>`;
        html += `<button class="page-btn" onclick="goToPage(${totalPages - 1})">${totalPages}</button>`;
    }

    html += `<button class="page-btn" ${isLast ? 'disabled' : ''} onclick="goToPage(${currentPage + 1})">Next &raquo;</button>`;
    container.innerHTML = html;
}

window.goToPage = function(page) {
    currentPage = page;
    loadComponents();
};

// ---- Filters ----
document.getElementById('admin-type-filter').addEventListener('change', (e) => {
    currentType = e.target.value;
    currentPage = 0;
    loadComponents();
});

let searchTimeout;
document.getElementById('admin-search').addEventListener('input', (e) => {
    clearTimeout(searchTimeout);
    searchTimeout = setTimeout(() => {
        currentSearch = e.target.value.trim();
        currentPage = 0;
        loadComponents();
    }, 300);
});

// ---- CRUD ----
document.getElementById('btn-add-component').addEventListener('click', () => {
    document.getElementById('component-modal-title').textContent = 'Add Component';
    document.getElementById('component-form').reset();
    document.getElementById('comp-edit-id').value = '';
    document.getElementById('detail-fields').innerHTML = '';
    document.getElementById('comp-submit-btn').textContent = 'Save';
    openModal('component-modal');
});

document.getElementById('comp-type').addEventListener('change', (e) => {
    renderDetailFields(e.target.value, {});
});

function renderDetailFields(type, data) {
    const container = document.getElementById('detail-fields');
    const fields = getFieldsForType(type);
    if (fields.length === 0) { container.innerHTML = ''; return; }
    container.innerHTML = `<h4>${type} Details</h4>` +
        fields.map(f => `
            <div class="form-group">
                <label for="detail-${f.key}">${f.label}</label>
                <input type="${f.inputType}" id="detail-${f.key}" class="input"
                    ${f.step ? `step="${f.step}"` : ''} ${f.min != null ? `min="${f.min}"` : ''}
                    value="${data[f.key] != null ? data[f.key] : ''}">
            </div>
        `).join('');
}

function getFieldsForType(type) {
    switch (type) {
        case 'CPU': return [
            { key: 'cpuSocket', label: 'Socket', inputType: 'text' },
            { key: 'cpuCores', label: 'Cores', inputType: 'number', min: 1 },
            { key: 'cpuThreads', label: 'Threads', inputType: 'number', min: 1 },
            { key: 'cpuBaseClock', label: 'Base Clock (GHz)', inputType: 'number', step: '0.01', min: 0 },
            { key: 'cpuBoostClock', label: 'Boost Clock (GHz)', inputType: 'number', step: '0.01', min: 0 },
            { key: 'cpuGamingScore', label: 'Gaming Score', inputType: 'number', min: 1 },
            { key: 'cpuMultiCoreScore', label: 'Multi-Core Score', inputType: 'number', min: 1 },
            { key: 'cpuIntegratedGraphics', label: 'Integrated Graphics (true/false)', inputType: 'text' },
        ];
        case 'GPU': return [
            { key: 'gpuVram', label: 'VRAM (GB)', inputType: 'number', min: 1 },
            { key: 'gpuLengthMm', label: 'Length (mm)', inputType: 'number', min: 1 },
            { key: 'gpuRecommendedPsu', label: 'Recommended PSU (W)', inputType: 'number', min: 1 },
            { key: 'gpuPerformanceScore', label: 'Performance Score', inputType: 'number', min: 0 },
        ];
        case 'MOTHERBOARD': return [
            { key: 'mbSocket', label: 'CPU Socket', inputType: 'text' },
            { key: 'mbChipset', label: 'Chipset', inputType: 'text' },
            { key: 'mbFormFactor', label: 'Form Factor', inputType: 'text' },
            { key: 'mbSupportedRamType', label: 'Supported RAM Type', inputType: 'text' },
            { key: 'mbRamSlots', label: 'RAM Slots', inputType: 'number', min: 1 },
            { key: 'mbM2Slots', label: 'M.2 Slots', inputType: 'number', min: 0 },
            { key: 'mbSataConnectors', label: 'SATA Connectors', inputType: 'number', min: 0 },
        ];
        case 'RAM': return [
            { key: 'ramCapacityGb', label: 'Capacity (GB)', inputType: 'number', min: 1 },
            { key: 'ramType', label: 'Type (DDR4/DDR5)', inputType: 'text' },
            { key: 'ramSpeedMhz', label: 'Speed (MHz)', inputType: 'number', min: 1 },
        ];
        case 'PSU': return [
            { key: 'psuWattage', label: 'Wattage (W)', inputType: 'number', min: 1 },
            { key: 'psuEfficiencyRating', label: 'Efficiency Rating', inputType: 'text' },
        ];
        case 'CASE': return [
            { key: 'caseSupportedFormFactor', label: 'Supported Form Factors', inputType: 'text' },
            { key: 'caseMaxGpuLengthMm', label: 'Max GPU Length (mm)', inputType: 'number', min: 1 },
            { key: 'caseMaxCoolerHeightMm', label: 'Max Cooler Height (mm)', inputType: 'number', min: 1 },
        ];
        case 'STORAGE': return [
            { key: 'storageCapacityGb', label: 'Capacity (GB)', inputType: 'number', min: 1 },
            { key: 'storageType', label: 'Type (HDD/SSD/NVMe)', inputType: 'text' },
            { key: 'storageInterfaceType', label: 'Interface (SATA/M.2)', inputType: 'text' },
            { key: 'storageReadSpeedMbps', label: 'Read Speed (MB/s)', inputType: 'number', min: 0 },
            { key: 'storageWriteSpeedMbps', label: 'Write Speed (MB/s)', inputType: 'number', min: 0 },
        ];
        case 'COOLER': return [
            { key: 'coolerType', label: 'Cooler Type', inputType: 'text' },
            { key: 'coolerFanSizeMm', label: 'Fan Size (mm)', inputType: 'number', min: 1 },
            { key: 'coolerMaxTdp', label: 'Max TDP (W)', inputType: 'number', min: 1 },
            { key: 'coolerSupportedSockets', label: 'Supported Sockets', inputType: 'text' },
            { key: 'coolerNoiseLevel', label: 'Noise Level (dB)', inputType: 'number', min: 0 },
            { key: 'coolerHeightMm', label: 'Height (mm, air coolers only)', inputType: 'number', min: 1 },
        ];
        default: return [];
    }
}

function detailsToRequestFields(type, details) {
    if (!details) return {};
    const map = {
        CPU: { socket: 'cpuSocket', cores: 'cpuCores', threads: 'cpuThreads', baseClock: 'cpuBaseClock', boostClock: 'cpuBoostClock', gamingScore: 'cpuGamingScore', multiCoreScore: 'cpuMultiCoreScore', integratedGraphics: 'cpuIntegratedGraphics' },
        GPU: { vram: 'gpuVram', lengthMm: 'gpuLengthMm', recommendedPsu: 'gpuRecommendedPsu', performanceScore: 'gpuPerformanceScore' },
        MOTHERBOARD: { socket: 'mbSocket', chipset: 'mbChipset', formFactor: 'mbFormFactor', supportedRamType: 'mbSupportedRamType', ramSlots: 'mbRamSlots', m2Slots: 'mbM2Slots', sataConnectors: 'mbSataConnectors' },
        RAM: { capacityGb: 'ramCapacityGb', type: 'ramType', speedMhz: 'ramSpeedMhz' },
        PSU: { wattage: 'psuWattage', efficiencyRating: 'psuEfficiencyRating' },
        CASE: { supportedFormFactor: 'caseSupportedFormFactor', maxGpuLengthMm: 'caseMaxGpuLengthMm', maxCoolerHeightMm: 'caseMaxCoolerHeightMm' },
        STORAGE: { capacityGb: 'storageCapacityGb', storageType: 'storageType', interfaceType: 'storageInterfaceType', readSpeedMbps: 'storageReadSpeedMbps', writeSpeedMbps: 'storageWriteSpeedMbps' },
        COOLER: { coolerType: 'coolerType', fanSizeMm: 'coolerFanSizeMm', maxTdp: 'coolerMaxTdp', supportedSockets: 'coolerSupportedSockets', noiseLevel: 'coolerNoiseLevel', heightMm: 'coolerHeightMm' },
    };
    const result = {};
    const mapping = map[type] || {};
    for (const [apiKey, reqKey] of Object.entries(mapping)) {
        if (details[apiKey] != null) result[reqKey] = details[apiKey];
    }
    return result;
}

window.editComponent = async function(id) {
    try {
        const comp = await apiFetch(`/components/${id}`);
        document.getElementById('component-modal-title').textContent = 'Edit Component';
        document.getElementById('comp-edit-id').value = id;
        document.getElementById('comp-name').value = comp.name;
        document.getElementById('comp-brand').value = comp.brand;
        document.getElementById('comp-type').value = comp.type;
        document.getElementById('comp-price').value = comp.price || '';
        document.getElementById('comp-power').value = comp.powerConsumption || '';
        document.getElementById('comp-image').value = comp.imageUrl || '';
        document.getElementById('comp-submit-btn').textContent = 'Update';

        const mapped = detailsToRequestFields(comp.type, comp.details);
        renderDetailFields(comp.type, mapped);

        openModal('component-modal');
    } catch (err) {
        toast(err.message, 'error');
    }
};

window.deleteComponent = async function(id) {
    if (!confirm('Delete this component?')) return;
    try {
        await apiFetch(`/components/${id}`, { method: 'DELETE' });
        toast('Component deleted');
        loadComponents();
    } catch (err) {
        toast(err.message, 'error');
    }
};

document.getElementById('component-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const editId = document.getElementById('comp-edit-id').value;
    const type = document.getElementById('comp-type').value;

    const body = {
        name: document.getElementById('comp-name').value,
        brand: document.getElementById('comp-brand').value,
        type: type,
        price: parseFloat(document.getElementById('comp-price').value) || null,
        powerConsumption: document.getElementById('comp-power').value !== '' ? parseInt(document.getElementById('comp-power').value) : null,
        imageUrl: document.getElementById('comp-image').value || null,
    };

    const fields = getFieldsForType(type);
    for (const f of fields) {
        const el = document.getElementById(`detail-${f.key}`);
        if (el && el.value !== '') {
            body[f.key] = f.inputType === 'number' ? (f.step ? parseFloat(el.value) : parseInt(el.value)) : el.value;
        }
    }

    try {
        if (editId) {
            await apiFetch(`/components/${editId}`, { method: 'PUT', body: JSON.stringify(body) });
            toast('Component updated');
        } else {
            await apiFetch('/components', { method: 'POST', body: JSON.stringify(body) });
            toast('Component created');
        }
        closeModal('component-modal');
        loadComponents();
    } catch (err) {
        toast(err.message, 'error');
    }
});

// ---- Auth gate ----
async function initAdmin() {
    const user = await RigLab.auth.requireAdmin();
    if (!user) return;
    loadComponents();
}

initAdmin();

