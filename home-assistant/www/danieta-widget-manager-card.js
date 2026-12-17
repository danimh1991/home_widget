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
      dialog{border:0;border-radius:18px;background:var(--card-background-color);color:var(--primary-text-color);width:min(820px,94vw);max-height:88vh}label{display:block;margin:10px 0}input,select,textarea{box-sizing:border-box;width:100%;padding:10px;border:1px solid var(--divider-color);border-radius:8px;background:transparent;color:inherit}.visual-options{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 12px}.widget-preview{padding:10px;border-radius:16px;background:#19232f;display:grid;gap:6px;margin:12px 0}.preview-item{min-height:62px;border-radius:14px;background:#2b3745;color:#fff;display:grid;place-items:center;text-align:center;font-size:12px}.preview-item.on{background:#62502e;color:#ffd36a}.entities{max-height:30vh;overflow:auto}.entity{display:flex;gap:8px;align-items:center}.entity input{width:auto}.actions{display:flex;justify-content:flex-end;gap:8px;margin-top:12px}.json-editor{min-height:48vh;resize:vertical;font:13px/1.45 ui-monospace,SFMono-Regular,Consolas,monospace}.json-error{color:var(--error-color);min-height:1.4em;white-space:pre-wrap}.sections-editor{display:grid;gap:10px}.section-editor{border:1px solid var(--divider-color);border-radius:12px;padding:10px}.section-toolbar{display:flex;gap:6px;justify-content:flex-end}.section-toolbar button{padding:5px 9px}.section-fields{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:0 10px}.composite-preview{background:#19232f;padding:12px;border-radius:16px;color:#fff}.preview-section{padding:8px 0;border-bottom:1px solid #3a4a59}.preview-grid{display:grid;gap:4px}.preview-card{min-height:40px;border-radius:8px;background:#263442;display:grid;place-items:center;font-size:10px}@media(max-width:700px){.section-fields,.visual-options{grid-template-columns:1fr}}
    </style>
    <div class="status"><span class="pill">${this.diagnostics.connected ? '● Conectado' : '○ Sin conexión'}</span><span class="pill">${this.inventory.length} entidades</span><span class="pill">${this.collections.length} colecciones</span></div>
    <div class="toolbar"><button id="new">Nueva simple</button><button id="new-composite">Nueva compuesta</button><button class="secondary" id="json-new">Nueva desde JSON</button><button class="secondary" id="json-import">Importar JSON</button><input id="json-file" type="file" accept="application/json,.json" hidden><button class="secondary" id="pair">Vincular móvil</button><button class="secondary" id="refresh">Actualizar</button></div>
    <div>${this.collections.map(c => `<div class="collection"><div><strong>${this.escape(c.name)}</strong><br><small>${c.visibility === 'shared' ? 'Compartida' : 'Personal'} · ${c.type === 'composite' ? 'Compuesta' : 'Simple'} · revisión ${c.revision}</small></div><div><button class="secondary edit" data-id="${c.id}">Editar</button> <button class="secondary json-edit" data-id="${c.id}">Editar JSON</button> <button class="secondary json-export" data-id="${c.id}">Exportar referencias</button> ${c.type === 'composite' ? `<button class="secondary json-export-self" data-id="${c.id}">Exportar autocontenida</button>` : ''} <button class="secondary delete" data-id="${c.id}">Eliminar</button></div></div>`).join('') || '<p>No hay colecciones.</p>'}</div>
    <dialog class="form-dialog"><form method="dialog"><h2>Editar colección</h2><input name="id" type="hidden"><input name="revision" type="hidden"><label>Nombre<input name="name" maxlength="80" required></label><label>Visibilidad<select name="visibility"><option value="shared">Compartida</option><option value="personal">Personal</option></select></label><div class="visual-options"><label>Diseño<select name="layout"><option value="auto">Automático</option><option value="compact-grid">Cuadrícula compacta</option><option value="standard-grid">Cuadrícula estándar</option><option value="detailed-grid">Cuadrícula detallada</option><option value="list">Lista</option><option value="cover-list">Filas de toldos</option></select></label><label>Tipo visual<select name="visualType"><option value="auto">Automático</option><option value="light">Luz</option><option value="button">Botón</option><option value="awning">Toldo</option><option value="thermostat">Termostato</option><option value="sensor">Sensor</option><option value="generic">Genérico</option></select></label><label>Tema<select name="theme"><option value="dark">Oscuro</option><option value="light">Claro</option><option value="system">Sistema</option></select></label><label>Columnas<input name="columns" type="number" min="1" max="8" placeholder="Automáticas"></label><label>Altura tarjeta (dp)<input name="cardHeightDp" type="number" min="48" max="180" placeholder="Según diseño"></label><label>Icono (dp)<input name="iconSizeDp" type="number" min="18" max="64" placeholder="Según diseño"></label><label>Texto (sp)<input name="textSizeSp" type="number" min="9" max="24" placeholder="Según diseño"></label><label>Separación (dp)<input name="gapDp" type="number" min="0" max="24" value="4"></label><label><input name="showSummary" type="checkbox" style="width:auto"> Mostrar resumen</label></div><div class="widget-preview" aria-label="Vista previa"></div><label>Dominio dinámico<select name="domain"><option value="">Ninguno</option>${Object.keys(groups).sort().map(d=>`<option value="${d}">${d} (${groups[d].length})</option>`).join('')}</select></label><div class="entities">${this.inventory.map(e=>`<label class="entity"><input type="checkbox" name="entity" value="${this.escape(e.entity_id)}"><span>${this.escape(e.name)} <small>${e.entity_id}</small></span></label>`).join('')}</div><div class="actions"><button class="secondary" value="cancel">Cancelar</button><button id="save" value="default">Guardar</button></div></form></dialog>
    <dialog class="composite-dialog"><form method="dialog"><h2>Editar colección compuesta</h2><input name="id" type="hidden"><input name="revision" type="hidden"><div class="visual-options"><label>Nombre<input name="name" maxlength="80" required></label><label>Visibilidad<select name="visibility"><option value="shared">Compartida</option><option value="personal">Personal</option></select></label><label>Fondo<input name="widgetBackground" value="#19232F" pattern="#[0-9A-Fa-f]{6}"></label><label>Separación entre secciones (dp)<input name="sectionGapDp" type="number" min="0" max="32" value="8"></label><label><input name="showTitle" type="checkbox" style="width:auto" checked> Mostrar título general</label><label><input name="showSeparators" type="checkbox" style="width:auto" checked> Mostrar separadores</label></div><div class="sections-editor"></div><button class="secondary add-section" type="button">Añadir sección</button><div class="composite-preview"></div><div class="actions"><button class="secondary" value="cancel">Cancelar</button><button class="save-composite" type="button">Guardar</button></div></form></dialog>
    <dialog class="json-dialog"><form method="dialog"><h2>Editar colección como JSON</h2><p>Para modificar una colección existente conserva <code>id</code> y <code>revision</code>.</p><textarea class="json-editor" name="json" spellcheck="false"></textarea><div class="json-error" role="alert"></div><div class="actions"><button class="secondary" value="cancel">Cancelar</button><button class="secondary" id="json-copy" type="button">Copiar</button><button id="json-save" type="button">Validar y guardar</button></div></form></dialog>`;
    this.querySelector('#new').onclick = () => this.openEditor();
    this.querySelector('#new-composite').onclick = () => this.openCompositeEditor();
    this.querySelector('#json-new').onclick = () => this.openJsonEditor();
    this.querySelector('#json-import').onclick = () => this.querySelector('#json-file').click();
    this.querySelector('#json-file').onchange = event => this.importJsonFile(event);
    this.querySelector('#refresh').onclick = () => { this._loaded=false; this.load(); };
    this.querySelector('#pair').onclick = () => this.pair();
    this.querySelectorAll('.edit').forEach(button => button.onclick = () => { const c=this.collections.find(c=>c.id===button.dataset.id); c.type==='composite'?this.openCompositeEditor(c):this.openEditor(c); });
    this.querySelectorAll('.json-edit').forEach(button => button.onclick = () => this.openJsonEditor(this.collections.find(c=>c.id===button.dataset.id)));
    this.querySelectorAll('.json-export').forEach(button => button.onclick = () => this.exportJson(this.collections.find(c=>c.id===button.dataset.id)));
    this.querySelectorAll('.json-export-self').forEach(button => button.onclick = () => this.exportJson(this.collections.find(c=>c.id===button.dataset.id), true));
    this.querySelectorAll('.delete').forEach(button => button.onclick = () => this.remove(button.dataset.id));
    this.querySelector('#save').onclick = event => this.save(event);
    this.querySelector('.form-dialog form').oninput = () => this.updatePreview();
    this.querySelector('#json-save').onclick = () => this.saveJson();
    this.querySelector('#json-copy').onclick = () => navigator.clipboard.writeText(this.querySelector('.json-editor').value);
    this.querySelector('.add-section').onclick = () => this.addCompositeSection();
    this.querySelector('.save-composite').onclick = () => this.saveComposite();
  }

  roombaEditor(form,collection){
    form.querySelector('[data-roomba]')?.remove();
    const previous=new Map((collection?.items||[]).map(x=>[x.entityId,x]));
    const all=[...form.querySelectorAll('[name=entity]')];
    const group=document.createElement('details');
    group.dataset.roomba='1';
    group.innerHTML='<summary style="cursor:pointer;padding:12px">Roomba · Controles y escenas</summary><p>Elige las acciones. La posición empieza en 1. Para estancias, expón una limpieza manual del Programador como botón y añádela en la lista general.</p>';
    const list=form.querySelector('.entities');
    list.before(group);
    for(const input of all){
      const id=input.value;
      if(/^button\.bicho_favorite_/.test(id)){
        if(!input.checked)input.closest('label').style.display='none';
        continue;
      }
      const favorite=id.startsWith('button.danieta_fav_');
      if(!favorite&&!/^script\.danieta_roomba_/.test(id)&&id!=='sensor.danieta_roomba'&&id!==this._hass.states['sensor.danieta_roomba']?.attributes.battery_id)continue;
      const item=previous.get(id),o=item?.overrides||{};
      const row=document.createElement('div');
      row.style.cssText='display:grid;grid-template-columns:1fr 90px;gap:6px;border-bottom:1px solid var(--divider-color);padding:10px 0';
      const label=input.closest('label');
      label.style.gridColumn='1/-1';row.append(label);
      row.insertAdjacentHTML('beforeend',`<input data-name maxlength="80" placeholder="Nombre opcional" aria-label="Nombre opcional"><input data-pos type="number" min="1" step="1" aria-label="Posición" placeholder="Orden">
        <select data-icon aria-label="Icono"><option value="mdi:robot-vacuum">Robot</option><option value="mdi:water-percent">Agua</option><option value="mdi:play-circle">Iniciar</option><option value="mdi:home-assistant">Casa</option><option value="mdi:gauge">Intensidad</option></select>
        ${favorite?'<label><input type="checkbox" data-confirm> Confirmar</label>':''}`);
      row.querySelector('[data-name]').value=o.name||'';
      row.querySelector('[data-pos]').value=item?item.position+1:'';
      const icons=row.querySelector('select');
      if(o.icon&&![...icons.options].some(x=>x.value===o.icon))icons.add(new Option(o.icon,o.icon));
      icons.value=o.icon||'mdi:robot-vacuum';
      if(favorite)row.querySelector('[data-confirm]').checked=item?o.primaryAction==='open-details':true;
      group.append(row)
    }
  }
  orderRoomba(form,collection){
    const positioned=[];
    for(const input of form.querySelectorAll('[data-roomba] [name=entity]:checked')){
      const row=input.closest('label').parentElement;
      const item=collection.items.find(x=>x.entityId===input.value);
      const overrides={...item.overrides,icon:row.querySelector('select').value};
      const name=row.querySelector('[data-name]').value.trim();
      if(name)overrides.name=name;else delete overrides.name;
      const confirm=row.querySelector('[data-confirm]');
      if(confirm)overrides.primaryAction=confirm.checked?'open-details':'execute';
      item.overrides=overrides;
      const position=Number(row.querySelector('[data-pos]').value);
      if(position)positioned.push([item,position]);
    }
    const items=collection.items.filter(item=>!positioned.some(([x])=>x===item));
    for(const [item,pos] of positioned.sort((a,b)=>a[1]-b[1]))items.splice(pos-1,0,item);
    collection.items=items.map((item,position)=>({...item,position}))
  }

  openEditor(collection) {
    const dialog = this.querySelector('.form-dialog'); const form = dialog.querySelector('form');
    const list=form.querySelector('.entities');
    for(const input of form.querySelectorAll('[data-roomba] [name=entity]'))list.append(input.closest('label'));
    form.reset();
    form.elements.id.value = collection?.id || ''; form.elements.revision.value = collection?.revision || '';
    form.elements.name.value = collection?.name || ''; form.elements.visibility.value = collection?.visibility || 'shared';
    form.elements.layout.value = collection?.appearance?.layout || 'auto'; form.elements.visualType.value = collection?.appearance?.defaultVisualType || 'auto'; form.elements.theme.value = collection?.appearance?.theme || 'dark'; form.elements.columns.value = collection?.appearance?.columns || ''; form.elements.cardHeightDp.value=collection?.appearance?.cardHeightDp||''; form.elements.iconSizeDp.value=collection?.appearance?.iconSizeDp||''; form.elements.textSizeSp.value=collection?.appearance?.textSizeSp||''; form.elements.gapDp.value=collection?.appearance?.horizontalGapDp??4; form.elements.showSummary.checked=collection?.appearance?.showSummary||false;
    const domainRule = collection?.rules?.find(r=>r.kind==='domain'&&r.operator==='include'); form.elements.domain.value = domainRule?.value || '';
    const selected = new Set(collection?.items?.filter(i=>i.source!=='rule').map(i=>i.entityId) || []); form.querySelectorAll('[name=entity]').forEach(x=>x.checked=selected.has(x.value)); this._editingCollection = collection; this.roombaEditor(form,collection); this.updatePreview(); dialog.showModal();
  }

  updatePreview() {
    const form=this.querySelector('.form-dialog form'); const preview=form.querySelector('.widget-preview'); const columns=Math.max(1,Math.min(5,Number(form.elements.columns.value)||3));
    preview.style.gridTemplateColumns=`repeat(${form.elements.layout.value==='cover-list'?1:columns},1fr)`; preview.style.background=form.elements.theme.value==='light'?'#eef3f8':'#19232f'; preview.style.gap=`${Number(form.elements.gapDp.value)||0}px`;
    const height=Number(form.elements.cardHeightDp.value)||62, icon=Number(form.elements.iconSizeDp.value)||26, text=Number(form.elements.textSizeSp.value)||11; preview.innerHTML=['Lámpara','Lamparita','Comedor','Cocina 1','Cocina 2','Terraza'].map((name,index)=>`<div class="preview-item ${index<2?'on':''}" style="min-height:${height}px;font-size:${text}px"><span style="font-size:${icon}px">◉</span>${name}</div>`).join('');
  }

  async save(event) {
    event.preventDefault(); const form = this.querySelector('form'); if (!form.reportValidity()) return;
    const id=form.elements.id.value; const previous=new Map((this._editingCollection?.items||[]).map(item=>[item.entityId,item])); const appearance={...this._editingCollection?.appearance,layout:form.elements.layout.value,defaultVisualType:form.elements.visualType.value,theme:form.elements.theme.value,automaticColumns:!form.elements.columns.value,showSummary:form.elements.showSummary.checked,horizontalGapDp:Number(form.elements.gapDp.value)||0,verticalGapDp:Number(form.elements.gapDp.value)||0}; for(const key of ['columns','cardHeightDp','iconSizeDp','textSizeSp'])delete appearance[key]; if(form.elements.columns.value)appearance.columns=Number(form.elements.columns.value); for(const key of ['cardHeightDp','iconSizeDp','textSizeSp'])if(form.elements[key].value)appearance[key]=Number(form.elements[key].value); const collection={name:form.elements.name.value,visibility:form.elements.visibility.value,rules:form.elements.domain.value?[{kind:'domain',operator:'include',value:form.elements.domain.value}]:[],items:[...form.querySelectorAll('[name=entity]:checked')].map((x,i)=>({entityId:x.value,position:i,source:'explicit',overrides:previous.get(x.value)?.overrides||{}})),appearance};
    this.orderRoomba(form,collection);
    if(id){collection.id=id;collection.revision=Number(form.elements.revision.value)}
    await this._hass.callWS({type:'danieta_widget_manager/collections/save',collection}); this.querySelector('.form-dialog').close(); this._loaded=false; await this.load();
  }

  openCompositeEditor(collection) {
    const dialog=this.querySelector('.composite-dialog'), form=dialog.querySelector('form'); form.reset();
    form.elements.id.value=collection?.id||''; form.elements.revision.value=collection?.revision||''; form.elements.name.value=collection?.name||'Danieta Home'; form.elements.visibility.value=collection?.visibility||'shared';
    form.elements.widgetBackground.value=collection?.appearance?.widgetBackground||'#19232F'; form.elements.sectionGapDp.value=collection?.appearance?.sectionGapDp??8; form.elements.showTitle.checked=collection?.appearance?.showTitle!==false; form.elements.showSeparators.checked=collection?.appearance?.showSectionSeparators!==false;
    this._compositeSections=structuredClone(collection?.sections||[]).sort((a,b)=>a.position-b.position);
    if(!this._compositeSections.length) this._compositeSections=[this.newSection('Iluminación')];
    this._editingComposite=collection; this.renderCompositeSections(); dialog.showModal();
  }

  newSection(name='Nueva sección') {
    return {id:crypto.randomUUID(),name,position:this._compositeSections?.length||0,visible:true,showTitle:true,rules:[],items:[],appearance:{layout:'compact-grid',columns:4,automaticColumns:false,cardHeightDp:56,horizontalGapDp:4,verticalGapDp:4}};
  }

  syncCompositeSections() {
    const rows=[...this.querySelectorAll('.section-editor')];
    this._compositeSections=rows.map((row,index)=>{
      const previous=this._compositeSections[index]||this.newSection(); const mode=row.querySelector('[name=mode]').value;
      const appearance={...previous.appearance,layout:row.querySelector('[name=layout]').value,automaticColumns:!row.querySelector('[name=columns]').value,horizontalGapDp:Number(row.querySelector('[name=gap]').value)||0,verticalGapDp:Number(row.querySelector('[name=gap]').value)||0};
      for(const key of ['columns','cardHeightDp','iconSizeDp','textSizeSp']){const field=row.querySelector(`[name=${key}]`);if(field?.value)appearance[key]=Number(field.value);else delete appearance[key]}
      const base={...previous,id:previous.id||crypto.randomUUID(),name:row.querySelector('[name=sectionName]').value.trim()||'Sección',position:index,visible:row.querySelector('[name=visible]').checked,showTitle:row.querySelector('[name=showTitle]').checked,appearance};
      if(mode==='reference') {
        delete base.rules; delete base.items;
        return {...base,collectionId:row.querySelector('[name=collectionId]').value};
      }
      delete base.collectionId;
      const old=new Map((previous.items||[]).map(item=>[item.entityId,item])); const ids=row.querySelector('[name=entities]').value.split(/[\s,;]+/).map(x=>x.trim()).filter(Boolean);
      return {...base,rules:previous.rules||[],items:ids.map((entityId,position)=>({entityId,position,source:'explicit',overrides:old.get(entityId)?.overrides||{}}))};
    });
  }

  renderCompositeSections() {
    const container=this.querySelector('.sections-editor'); const choices=this.collections.filter(c=>c.id!==this._editingComposite?.id).map(c=>`<option value="${c.id}">${this.escape(c.name)} (${c.type==='composite'?'compuesta':'simple'})</option>`).join('');
    container.innerHTML=this._compositeSections.map((section,index)=>{const reference=Boolean(section.collectionId);return `<div class="section-editor" data-index="${index}"><div class="section-toolbar"><button type="button" class="move-up" ${index===0?'disabled':''}>↑</button><button type="button" class="move-down" ${index===this._compositeSections.length-1?'disabled':''}>↓</button><button type="button" class="duplicate-section">Duplicar</button><button type="button" class="remove-section">Eliminar</button></div><div class="section-fields"><label>Nombre<input name="sectionName" maxlength="80" value="${this.escape(section.name)}"></label><label>Origen<select name="mode"><option value="reference" ${reference?'selected':''}>Colección existente</option><option value="embedded" ${!reference?'selected':''}>Sección integrada</option></select></label>${reference?`<label>Colección<select name="collectionId">${choices}</select></label>`:`<label style="grid-column:span 2">Entity IDs separados por comas<textarea name="entities">${this.escape((section.items||[]).map(i=>i.entityId).join(', '))}</textarea></label>`}<label>Diseño<select name="layout"><option value="compact-grid">Cuadrícula compacta</option><option value="standard-grid">Cuadrícula estándar</option><option value="detailed-grid">Cuadrícula detallada</option><option value="list">Lista</option><option value="cover-list">Toldos</option><option value="auto">Automático</option></select></label><label>Columnas<input name="columns" type="number" min="1" max="8" value="${section.appearance?.columns??''}" placeholder="Automáticas"></label><label>Altura (dp)<input name="cardHeightDp" type="number" min="48" max="180" value="${section.appearance?.cardHeightDp??''}"></label><label>Icono (dp)<input name="iconSizeDp" type="number" min="18" max="64" value="${section.appearance?.iconSizeDp??''}"></label><label>Texto (sp)<input name="textSizeSp" type="number" min="9" max="24" value="${section.appearance?.textSizeSp??''}"></label><label>Separación (dp)<input name="gap" type="number" min="0" max="24" value="${section.appearance?.horizontalGapDp??4}"></label><label><input name="visible" type="checkbox" style="width:auto" ${section.visible!==false?'checked':''}> Visible</label><label><input name="showTitle" type="checkbox" style="width:auto" ${section.showTitle!==false?'checked':''}> Mostrar título</label></div></div>`}).join('');
    [...container.querySelectorAll('.section-editor')].forEach((row,index)=>{const s=this._compositeSections[index];row.querySelector('[name=layout]').value=s.appearance?.layout||'auto';if(s.collectionId){row.querySelector('[name=collectionId]').value=s.collectionId;if(!row.querySelector('[name=collectionId]').value)row.querySelector('[name=collectionId]').insertAdjacentHTML('afterbegin',`<option value="${s.collectionId}" selected>Referencia no disponible (${s.collectionId})</option>`)}row.querySelector('[name=mode]').onchange=()=>{this.syncCompositeSections();const current=this._compositeSections[index];if(row.querySelector('[name=mode]').value==='reference'){delete current.rules;delete current.items;current.collectionId=this.collections.find(c=>c.id!==this._editingComposite?.id)?.id||''}else{delete current.collectionId;current.rules=[];current.items=[]}this.renderCompositeSections()};row.querySelector('.move-up').onclick=()=>this.moveSection(index,-1);row.querySelector('.move-down').onclick=()=>this.moveSection(index,1);row.querySelector('.duplicate-section').onclick=()=>this.duplicateSection(index);row.querySelector('.remove-section').onclick=()=>this.removeSection(index);row.oninput=()=>this.updateCompositePreview()});
    this.updateCompositePreview();
  }

  addCompositeSection(){this.syncCompositeSections();this._compositeSections.push(this.newSection());this.renderCompositeSections()}
  moveSection(index,delta){this.syncCompositeSections();const target=index+delta;if(target<0||target>=this._compositeSections.length)return;[this._compositeSections[index],this._compositeSections[target]]=[this._compositeSections[target],this._compositeSections[index]];this.renderCompositeSections()}
  duplicateSection(index){this.syncCompositeSections();const copy=structuredClone(this._compositeSections[index]);copy.id=crypto.randomUUID();copy.name+=` (copia)`;this._compositeSections.splice(index+1,0,copy);this.renderCompositeSections()}
  removeSection(index){this.syncCompositeSections();if(this._compositeSections.length===1)return alert('Una colección compuesta necesita al menos una sección.');this._compositeSections.splice(index,1);this.renderCompositeSections()}

  updateCompositePreview(){this.syncCompositeSections();const form=this.querySelector('.composite-dialog form'), preview=form.querySelector('.composite-preview');preview.style.background=form.elements.widgetBackground.value||'#19232F';preview.innerHTML=`<strong>${this.escape(form.elements.name.value||'Danieta Home')}</strong>`+this._compositeSections.filter(s=>s.visible!==false).map(s=>{const cols=s.appearance.columns||3;const source=s.collectionId?this.collections.find(c=>c.id===s.collectionId):s;const count=Math.min((source?.items||[]).length||cols,10);return `<div class="preview-section">${s.showTitle!==false?`<b>${this.escape(s.name)}</b>`:''}<div class="preview-grid" style="grid-template-columns:repeat(${s.appearance.layout==='cover-list'?1:cols},1fr)">${Array.from({length:count},(_,i)=>`<span class="preview-card">${i+1}</span>`).join('')}</div></div>`}).join('')}

  async saveComposite(){const dialog=this.querySelector('.composite-dialog'),form=dialog.querySelector('form');if(!form.reportValidity())return;this.syncCompositeSections();const collection={name:form.elements.name.value,visibility:form.elements.visibility.value,type:'composite',rules:[],items:[],appearance:{...this._editingComposite?.appearance,theme:'dark',widgetBackground:form.elements.widgetBackground.value,showTitle:form.elements.showTitle.checked,showConnectionIndicator:true,showRefreshButton:true,sectionGapDp:Number(form.elements.sectionGapDp.value)||0,showSectionSeparators:form.elements.showSeparators.checked},sections:this._compositeSections.map((s,i)=>({...s,position:i}))};if(form.elements.id.value){collection.id=form.elements.id.value;collection.revision=Number(form.elements.revision.value)}await this._hass.callWS({type:'danieta_widget_manager/collections/save',collection});dialog.close();this._loaded=false;await this.load()}

  openJsonEditor(collection) {
    const dialog = this.querySelector('.json-dialog');
    const document = collection ? this.collectionJson(collection) : {
      name: 'Nueva colección',
      visibility: 'shared',
      type: 'simple',
      rules: [],
      items: [],
      appearance: {},
      sections: [],
    };
    this.openJsonText(JSON.stringify(document, null, 2));
  }

  collectionJson(collection) {
    return {
      id: collection.id,
      revision: collection.revision,
      name: collection.name,
      visibility: collection.visibility,
      type: collection.type || 'simple',
      rules: collection.rules || [],
      items: (collection.items || []).filter(item => item.source !== 'rule'),
      appearance: collection.appearance || {},
      sections: (collection.sections || []).map(section => section.collectionId ? section : ({...section,items:(section.items||[]).filter(item=>item.source!=='rule')})),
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

  exportJson(collection, selfContained=false) {
    const document=this.collectionJson(collection);
    if(selfContained&&document.type==='composite'){const missing=document.sections.find(section=>section.collectionId&&!this.collections.some(c=>c.id===section.collectionId));if(missing)return alert(`No se puede exportar: falta la colección referenciada por ${missing.name}.`);document.sections=document.sections.map(section=>{if(!section.collectionId)return section;const source=this.collections.find(c=>c.id===section.collectionId);const {collectionId,...rest}=section;return {...rest,rules:source.rules||[],items:(source.items||[]).filter(item=>item.source!=='rule'),appearance:{...(source.appearance||{}),...(section.appearance||{})}}})}
    const text = JSON.stringify(document, null, 2);
    const url = URL.createObjectURL(new Blob([text], {type:'application/json'}));
    const link = document.createElement('a');
    const safeName = collection.name.toLowerCase().replace(/[^a-z0-9_-]+/g, '-').replace(/^-|-$/g, '') || 'coleccion';
    link.href = url; link.download = `${safeName}${selfContained?'-autocontenida':''}.json`; link.click(); URL.revokeObjectURL(url);
  }

  validateJsonCollection(value) {
    if (!value || Array.isArray(value) || typeof value !== 'object') throw new Error('El JSON debe ser un objeto.');
    if (typeof value.name !== 'string' || !value.name.trim() || value.name.length > 80) throw new Error('name debe contener entre 1 y 80 caracteres.');
    if (!['shared', 'personal'].includes(value.visibility)) throw new Error('visibility debe ser shared o personal.');
    value.type=value.type||((value.sections||[]).length?'composite':'simple'); if(!['simple','composite'].includes(value.type))throw new Error('type debe ser simple o composite.');
    if (!Array.isArray(value.rules)) throw new Error('rules debe ser un array.');
    if (!Array.isArray(value.items)) throw new Error('items debe ser un array.');
    if (!value.appearance || Array.isArray(value.appearance) || typeof value.appearance !== 'object') throw new Error('appearance debe ser un objeto.');
    value.sections=Array.isArray(value.sections)?value.sections:[];
    value.items.forEach((item, index) => {
      if (!item || typeof item.entityId !== 'string' || !/^[a-z0-9_]+\.[a-z0-9_]+$/.test(item.entityId)) throw new Error(`items[${index}].entityId no es válido.`);
      item.position = Number.isInteger(item.position) ? item.position : index;
      item.source = 'explicit';
      item.overrides = item.overrides && typeof item.overrides === 'object' ? item.overrides : {};
    });
    if(value.type==='composite'){
      if(!value.sections.length)throw new Error('Una colección composite necesita sections.');if(value.items.length||value.rules.length)throw new Error('Una colección composite define entidades dentro de sections.');const ids=new Set();
      value.sections.forEach((section,index)=>{if(!section||typeof section!=='object')throw new Error(`sections[${index}] no es válida.`);if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(section.id||''))throw new Error(`sections[${index}].id debe ser UUID.`);if(ids.has(section.id))throw new Error('Los id de sección deben ser únicos.');ids.add(section.id);section.position=Number.isInteger(section.position)?section.position:index;section.visible=section.visible!==false;section.appearance=section.appearance&&typeof section.appearance==='object'?section.appearance:{};if(section.collectionId){if(!/^[0-9a-f-]{36}$/i.test(section.collectionId))throw new Error(`sections[${index}].collectionId no es válido.`);delete section.rules;delete section.items}else{section.rules=Array.isArray(section.rules)?section.rules:[];section.items=Array.isArray(section.items)?section.items:[];section.items.forEach((item,itemIndex)=>{if(!item||!/^[a-z0-9_]+\.[a-z0-9_]+$/.test(item.entityId||''))throw new Error(`sections[${index}].items[${itemIndex}] no es válido.`);item.position=Number.isInteger(item.position)?item.position:itemIndex;item.source='explicit';item.overrides=item.overrides&&typeof item.overrides==='object'?item.overrides:{}})}})
    }else if(value.sections.length)throw new Error('Una colección simple no puede contener sections.');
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

