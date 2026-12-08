class DanietaWidgetManagerCard extends HTMLElement {
  set hass(value) {
    this._hass = value;
    if (!this._loaded) this.load();
  }

  setConfig(config) { this._config = config || {}; }
  getCardSize() { return 8; }
  static getStubConfig() { return {}; }

  async load() {
    this._loaded = true;
    this.innerHTML = `<ha-card header="Danieta Widget Manager"><div class="dw-body"><p>Cargando…</p></div></ha-card>`;
    this.style.display = 'block';
    this.renderRoot = this.querySelector('.dw-body');
    try {
      const [collections, inventory, diagnostics] = await Promise.all([
        this._hass.callWS({type:'danieta_widget_manager/collections/list'}),
        this._hass.callWS({type:'danieta_widget_manager/inventory'}),
        this._hass.callWS({type:'danieta_widget_manager/diagnostics'}),
      ]);
      this.collections = collections.items;
      this.inventory = inventory.items;
      this.diagnostics = diagnostics;
      this.render();
    } catch (error) {
      this.renderRoot.textContent = `Error: ${error.message}`;
    }
  }

  escape(value) {
    return String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  }

  render() {
    const groups = Object.groupBy(this.inventory, item => item.domain);
    this.renderRoot.innerHTML = `<style>
      .dw-body{padding:0 16px 18px}.status{display:flex;gap:12px;flex-wrap:wrap;margin-bottom:12px}.pill{padding:6px 10px;border-radius:20px;background:var(--secondary-background-color)}
      .toolbar{display:flex;gap:8px;margin:12px 0}.collection{border:1px solid var(--divider-color);border-radius:14px;padding:12px;margin:8px 0;display:grid;grid-template-columns:1fr auto;gap:8px}
      button{border:0;border-radius:20px;padding:9px 14px;background:var(--primary-color);color:var(--text-primary-color);cursor:pointer}button.secondary{background:var(--secondary-background-color);color:var(--primary-text-color)}
      dialog{border:0;border-radius:18px;background:var(--card-background-color);color:var(--primary-text-color);width:min(720px,92vw);max-height:85vh}label{display:block;margin:10px 0}input,select,textarea{box-sizing:border-box;width:100%;padding:10px;border:1px solid var(--divider-color);border-radius:8px;background:transparent;color:inherit}.entities{max-height:38vh;overflow:auto}.entity{display:flex;gap:8px;align-items:center}.entity input{width:auto}.actions{display:flex;justify-content:flex-end;gap:8px;margin-top:12px}.json-editor{min-height:48vh;resize:vertical;font:13px/1.45 ui-monospace,SFMono-Regular,Consolas,monospace}.json-error{color:var(--error-color);min-height:1.4em;white-space:pre-wrap}
    </style>
    <div class="status"><span class="pill">${this.diagnostics.connected ? '● Conectado' : '○ Sin conexión'}</span><span class="pill">${this.inventory.length} entidades</span><span class="pill">${this.collections.length} colecciones</span></div>
    <div class="toolbar"><button id="new">Nueva colección</button><button class="secondary" id="json-new">Nueva desde JSON</button><button class="secondary" id="json-import">Importar JSON</button><input id="json-file" type="file" accept="application/json,.json" hidden><button class="secondary" id="pair">Vincular móvil</button><button class="secondary" id="refresh">Actualizar</button></div>
    <div>${this.collections.map(c => `<div class="collection"><div><strong>${this.escape(c.name)}</strong><br><small>${c.visibility === 'shared' ? 'Compartida' : 'Personal'} · revisión ${c.revision}</small></div><div><button class="secondary edit" data-id="${c.id}">Editar</button> <button class="secondary json-edit" data-id="${c.id}">Editar JSON</button> <button class="secondary json-export" data-id="${c.id}">Exportar</button> <button class="secondary delete" data-id="${c.id}">Eliminar</button></div></div>`).join('') || '<p>No hay colecciones.</p>'}</div>
    <dialog class="form-dialog"><form method="dialog"><h2>Editar colección</h2><input name="id" type="hidden"><input name="revision" type="hidden"><label>Nombre<input name="name" maxlength="80" required></label><label>Visibilidad<select name="visibility"><option value="shared">Compartida</option><option value="personal">Personal</option></select></label><label>Dominio dinámico<select name="domain"><option value="">Ninguno</option>${Object.keys(groups).sort().map(d=>`<option value="${d}">${d} (${groups[d].length})</option>`).join('')}</select></label><div class="entities">${this.inventory.map(e=>`<label class="entity"><input type="checkbox" name="entity" value="${this.escape(e.entity_id)}"><span>${this.escape(e.name)} <small>${e.entity_id}</small></span></label>`).join('')}</div><div class="actions"><button class="secondary" value="cancel">Cancelar</button><button id="save" value="default">Guardar</button></div></form></dialog>
    <dialog class="json-dialog"><form method="dialog"><h2>Editar colección como JSON</h2><p>Para modificar una colección existente conserva <code>id</code> y <code>revision</code>.</p><textarea class="json-editor" name="json" spellcheck="false"></textarea><div class="json-error" role="alert"></div><div class="actions"><button class="secondary" value="cancel">Cancelar</button><button class="secondary" id="json-copy" type="button">Copiar</button><button id="json-save" type="button">Validar y guardar</button></div></form></dialog>`;
    this.querySelector('#new').onclick = () => this.openEditor();
    this.querySelector('#json-new').onclick = () => this.openJsonEditor();
    this.querySelector('#json-import').onclick = () => this.querySelector('#json-file').click();
    this.querySelector('#json-file').onchange = event => this.importJsonFile(event);
    this.querySelector('#refresh').onclick = () => { this._loaded=false; this.load(); };
    this.querySelector('#pair').onclick = () => this.pair();
    this.querySelectorAll('.edit').forEach(button => button.onclick = () => this.openEditor(this.collections.find(c=>c.id===button.dataset.id)));
    this.querySelectorAll('.json-edit').forEach(button => button.onclick = () => this.openJsonEditor(this.collections.find(c=>c.id===button.dataset.id)));
    this.querySelectorAll('.json-export').forEach(button => button.onclick = () => this.exportJson(this.collections.find(c=>c.id===button.dataset.id)));
    this.querySelectorAll('.delete').forEach(button => button.onclick = () => this.remove(button.dataset.id));
    this.querySelector('#save').onclick = event => this.save(event);
    this.querySelector('#json-save').onclick = () => this.saveJson();
    this.querySelector('#json-copy').onclick = () => navigator.clipboard.writeText(this.querySelector('.json-editor').value);
  }

  openEditor(collection) {
    const dialog = this.querySelector('.form-dialog'); const form = dialog.querySelector('form'); form.reset();
    form.elements.id.value = collection?.id || ''; form.elements.revision.value = collection?.revision || '';
    form.elements.name.value = collection?.name || ''; form.elements.visibility.value = collection?.visibility || 'shared';
    const domainRule = collection?.rules?.find(r=>r.kind==='domain'&&r.operator==='include'); form.elements.domain.value = domainRule?.value || '';
    const selected = new Set(collection?.items?.filter(i=>i.source!=='rule').map(i=>i.entityId) || []); form.querySelectorAll('[name=entity]').forEach(x=>x.checked=selected.has(x.value)); dialog.showModal();
  }

  async save(event) {
    event.preventDefault(); const form = this.querySelector('form'); if (!form.reportValidity()) return;
    const id=form.elements.id.value; const collection={name:form.elements.name.value,visibility:form.elements.visibility.value,rules:form.elements.domain.value?[{kind:'domain',operator:'include',value:form.elements.domain.value}]:[],items:[...form.querySelectorAll('[name=entity]:checked')].map((x,i)=>({entityId:x.value,position:i,source:'explicit',overrides:{}})),appearance:{}};
    if(id){collection.id=id;collection.revision=Number(form.elements.revision.value)}
    await this._hass.callWS({type:'danieta_widget_manager/collections/save',collection}); this.querySelector('.form-dialog').close(); this._loaded=false; await this.load();
  }

  openJsonEditor(collection) {
    const dialog = this.querySelector('.json-dialog');
    const document = collection ? this.collectionJson(collection) : {
      name: 'Nueva colección',
      visibility: 'shared',
      rules: [],
      items: [],
      appearance: {},
    };
    this.openJsonText(JSON.stringify(document, null, 2));
  }

  collectionJson(collection) {
    return {
      id: collection.id,
      revision: collection.revision,
      name: collection.name,
      visibility: collection.visibility,
      rules: collection.rules || [],
      items: (collection.items || []).filter(item => item.source !== 'rule'),
      appearance: collection.appearance || {},
    };
  }

  openJsonText(text) {
    const dialog = this.querySelector('.json-dialog');
    dialog.querySelector('.json-editor').value = text;
    dialog.querySelector('.json-error').textContent = '';
    dialog.showModal();
  }

  async importJsonFile(event) {
    const input = event.currentTarget; const file = input.files?.[0];
    if (!file) return;
    try {
      const value = JSON.parse(await file.text());
      this.validateJsonCollection(value);
      this.openJsonText(JSON.stringify(value, null, 2));
    } catch (reason) {
      alert(`No se pudo importar: ${reason.message || reason}`);
    } finally {
      input.value = '';
    }
  }

  exportJson(collection) {
    const text = JSON.stringify(this.collectionJson(collection), null, 2);
    const url = URL.createObjectURL(new Blob([text], {type:'application/json'}));
    const link = document.createElement('a');
    const safeName = collection.name.toLowerCase().replace(/[^a-z0-9_-]+/g, '-').replace(/^-|-$/g, '') || 'coleccion';
    link.href = url; link.download = `${safeName}.json`; link.click(); URL.revokeObjectURL(url);
  }

  validateJsonCollection(value) {
    if (!value || Array.isArray(value) || typeof value !== 'object') throw new Error('El JSON debe ser un objeto.');
    if (typeof value.name !== 'string' || !value.name.trim() || value.name.length > 80) throw new Error('name debe contener entre 1 y 80 caracteres.');
    if (!['shared', 'personal'].includes(value.visibility)) throw new Error('visibility debe ser shared o personal.');
    if (!Array.isArray(value.rules)) throw new Error('rules debe ser un array.');
    if (!Array.isArray(value.items)) throw new Error('items debe ser un array.');
    if (!value.appearance || Array.isArray(value.appearance) || typeof value.appearance !== 'object') throw new Error('appearance debe ser un objeto.');
    value.items.forEach((item, index) => {
      if (!item || typeof item.entityId !== 'string' || !/^[a-z0-9_]+\.[a-z0-9_]+$/.test(item.entityId)) throw new Error(`items[${index}].entityId no es válido.`);
      item.position = Number.isInteger(item.position) ? item.position : index;
      item.source = 'explicit';
      item.overrides = item.overrides && typeof item.overrides === 'object' ? item.overrides : {};
    });
    if (value.id && (!Number.isInteger(value.revision) || value.revision < 1)) throw new Error('Para modificar una colección debes conservar su revision.');
    return value;
  }

  async saveJson() {
    const dialog = this.querySelector('.json-dialog'); const error = dialog.querySelector('.json-error');
    try {
      error.textContent = '';
      const collection = this.validateJsonCollection(JSON.parse(dialog.querySelector('.json-editor').value));
      await this._hass.callWS({type:'danieta_widget_manager/collections/save',collection});
      dialog.close(); this._loaded=false; await this.load();
    } catch (reason) {
      error.textContent = `No se pudo guardar: ${reason.message || reason}`;
    }
  }

  async remove(id) { if (!confirm('¿Eliminar esta colección? Los widgets conservarán un aviso hasta elegir otra.')) return; await this._hass.callWS({type:'danieta_widget_manager/collections/delete',collection_id:id}); this._loaded=false; await this.load(); }
  async pair() { const result=await this._hass.callWS({type:'danieta_widget_manager/pairing/create'}); alert(`Código de un solo uso: ${result.code}\nCaduca en 5 minutos.`); }
}
customElements.define('danieta-widget-manager-card', DanietaWidgetManagerCard);
window.customCards = window.customCards || [];
window.customCards.push({type:'danieta-widget-manager-card',name:'Danieta Widget Manager',description:'Gestiona colecciones y vincula móviles.'});

