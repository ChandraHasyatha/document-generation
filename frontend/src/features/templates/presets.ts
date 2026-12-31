import type { TemplateInput } from '../../types/api';

export type TemplatePresetName = 'INVOICE' | 'CERTIFICATE';

export const templatePresets: Record<TemplatePresetName, TemplateInput> = {
  INVOICE: {
    name: 'Professional Invoice',
    type: 'INVOICE',
    html: `<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Invoice {{invoiceNumber}}</title></head><body>
<div class="invoice">
  <header class="top"><div><h1>INVOICE</h1><p class="muted">{{company.name}}</p></div><div class="number"><strong>{{invoiceNumber}}</strong><br />Issued {{invoiceDate}}</div></header>
  <div class="company"><strong>{{company.name}}</strong><br />{{company.address}}<br />{{company.email}} · {{company.phone}}</div>
  <section class="bill"><div><span class="label">BILL TO</span><h2>{{customer.name}}</h2><p>{{customer.address}}<br />{{customer.email}}</p></div><div class="due"><span class="label">PAYMENT DUE</span><strong>{{payment.dueDate}}</strong></div></section>
  <table><thead><tr><th>DESCRIPTION</th><th class="right">QTY</th><th class="right">UNIT PRICE</th><th class="right">AMOUNT</th></tr></thead><tbody>
    {{#items}}<tr><td><strong>{{name}}</strong><br /><span class="muted">{{description}}</span></td><td class="right">{{quantity}}</td><td class="right">&#36;{{unitPrice}}</td><td class="right">&#36;{{lineTotal}}</td></tr>{{/items}}
  </tbody></table>
  <section class="totals"><div>Subtotal <strong>&#36;{{subtotal}}</strong></div><div>Tax ({{taxRate}}%) <strong>&#36;{{taxAmount}}</strong></div><div class="grand">Total due <strong>&#36;{{grandTotal}}</strong></div></section>
  <footer><h2>Payment information</h2><p>{{payment.method}} · {{payment.instructions}}</p><p class="muted">{{company.name}} · Thank you for your business.</p></footer>
</div></body></html>`,
    css: `@page { size: A4; margin: 18mm; } body { font-family: sans-serif; color: #202b3c; font-size: 10pt; } .invoice { width: 100%; } .top { display: flex; justify-content: space-between; border-bottom: 3px solid #3156d3; padding-bottom: 16px; } h1 { color: #3156d3; font-size: 26pt; margin: 0 0 4px; } h2 { font-size: 12pt; margin: 8px 0 4px; } p { line-height: 1.5; margin: 4px 0; } .number, .right { text-align: right; } .company { margin: 18px 0 22px; line-height: 1.6; } .bill { display: flex; justify-content: space-between; padding: 14px; background: #f3f5fa; } .label { color: #68758a; font-size: 8pt; letter-spacing: 1px; } .due { text-align: right; } table { width: 100%; border-collapse: collapse; margin-top: 24px; } th { color: #59677d; font-size: 8pt; border-bottom: 1px solid #cbd2dd; padding: 9px 5px; text-align: left; } td { border-bottom: 1px solid #e3e7ed; padding: 11px 5px; } .muted { color: #748096; } .totals { width: 48%; margin: 18px 0 0 auto; } .totals div { display: flex; justify-content: space-between; padding: 6px 0; } .grand { border-top: 2px solid #3156d3; margin-top: 5px; padding-top: 10px !important; font-size: 13pt; } footer { margin-top: 30px; border-top: 1px solid #dfe4ec; padding-top: 12px; }`,
    sampleData: JSON.stringify({
      company: { name: 'Northstar Studio', address: '48 Market Street, Portland, OR 97205', email: 'billing@northstar.example', phone: '(503) 555-0148' },
      invoiceNumber: 'NS-2026-0042', invoiceDate: 'December 31, 2026',
      customer: { name: 'Avery Chen', address: '120 Pine Avenue, Seattle, WA 98101', email: 'avery@example.test' },
      items: [
        { name: 'Brand identity design', description: 'Logo, color system, and usage guide', quantity: 1, unitPrice: 1250 },
        { name: 'Website design', description: 'Five responsive page designs', quantity: 8, unitPrice: 95 },
      ],
      taxRate: 8.5,
      payment: { dueDate: 'January 30, 2027', method: 'Bank transfer', instructions: 'Reference invoice NS-2026-0042' },
    }, null, 2),
  },
  CERTIFICATE: {
    name: 'Certificate of Achievement',
    type: 'CERTIFICATE',
    html: `<html xmlns="http://www.w3.org/1999/xhtml"><head><title>{{certificateTitle}}</title></head><body><main class="certificate">
  <div class="organization">{{organization.name}}</div><div class="rule"></div>
  <p class="eyebrow">PROUDLY PRESENTS THIS CERTIFICATE TO</p><h1>{{recipient.name}}</h1>
  <p class="intro">In recognition of successfully completing</p><h2>{{achievement.name}}</h2><p class="description">{{achievement.description}}</p>
  <p class="issued">Issued {{issueDate}} <span>·</span> Certificate ID {{certificateId}}</p>
  <section class="signatures"><div><div class="signature">{{authorizedPerson.signatureText}}</div><div class="line"></div><strong>{{authorizedPerson.name}}</strong><br />{{authorizedPerson.title}}</div><div class="seal">{{organization.sealText}}</div></section>
</main></body></html>`,
    css: `@page { size: A4 landscape; margin: 16mm; } body { font-family: Georgia, serif; color: #23324a; text-align: center; } .certificate { border: 7px double #b18a3b; padding: 38px 55px; min-height: 470px; } .organization { text-transform: uppercase; letter-spacing: 3px; font: bold 13pt sans-serif; color: #3156d3; } .rule { width: 80px; height: 2px; background: #b18a3b; margin: 18px auto 28px; } .eyebrow { font: 9pt sans-serif; letter-spacing: 2px; color: #78849a; } h1 { font-size: 34pt; font-weight: normal; margin: 14px 0; color: #172b4d; } .intro { margin-top: 26px; } h2 { font-size: 19pt; color: #3156d3; margin: 8px 0; } .description { max-width: 620px; margin: 10px auto; line-height: 1.5; } .issued { margin-top: 24px; font: 9pt sans-serif; color: #68758a; } .issued span { margin: 0 8px; } .signatures { display: flex; align-items: end; justify-content: space-between; margin-top: 38px; font: 9pt sans-serif; } .signatures > div:first-child { width: 220px; } .signature { font: italic 20pt cursive; min-height: 30px; } .line { border-top: 1px solid #526078; margin-bottom: 7px; } .seal { border: 2px solid #b18a3b; border-radius: 50%; width: 78px; height: 78px; display: flex; align-items: center; justify-content: center; font-size: 8pt; color: #8e6b25; }`,
    sampleData: JSON.stringify({
      organization: { name: 'Northstar Learning Institute', sealText: 'LEARN · GROW · LEAD' },
      certificateTitle: 'Certificate of Achievement',
      recipient: { name: 'Jordan Rivera' },
      achievement: { name: 'Advanced Product Design', description: 'For completing the 12-week program and demonstrating excellence in research, prototyping, and accessible design.' },
      issueDate: 'December 31, 2026', certificateId: 'NLI-APD-2026-0184',
      authorizedPerson: { name: 'Morgan Ellis', title: 'Director of Learning', signatureText: 'Morgan Ellis' },
    }, null, 2),
  },
};
