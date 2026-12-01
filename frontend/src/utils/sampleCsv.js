export const SAMPLE_CSV_CONTENT = [
  'full_name,email,phone,age,state,postal_code',
  'Aarav Sharma,aarav.sharma@example.test,+919876501001,31,KA,560001',
  'Meera Nair,meera.nair@example.test,9876501002,28,KL,682001',
  'Kabir Verma,kabir.verma@example.test,+91 9876501003,42,MH,400001',
  'Diya Patel,diya.patel@example.test,9876501004,35,GJ,380001',
].join('\n') + '\n';

export function triggerBlobDownload(blob, filename) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function downloadSampleContactsCsv() {
  const blob = new Blob([SAMPLE_CSV_CONTENT], { type: 'text/csv;charset=utf-8;' });
  triggerBlobDownload(blob, 'leadflow-sample-contacts.csv');
}
