import { useEffect, useState } from 'react';
import { fetchPublicAppUrlApi, updatePublicAppUrlApi } from '../../api/adminSettingsApi';
import AlertBanner from '../../components/AlertBanner';
import LoadingSpinner from '../../components/LoadingSpinner';
import { getErrorMessage } from '../../utils/errorFormatter';
import '../shared/AnalyticsPage.css';

export default function AdminSettingsPage() {
  const [url, setUrl] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    let active = true;
    fetchPublicAppUrlApi()
      .then((setting) => { if (active) setUrl(setting.url ?? ''); })
      .catch((err) => { if (active) setError(getErrorMessage(err, 'Unable to load application settings.')); })
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, []);

  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    setSuccess('');
    try {
      const setting = await updatePublicAppUrlApi(url.trim());
      setUrl(setting.url);
      setSuccess('Public application URL saved. New campaign emails will use this address immediately.');
    } catch (err) {
      setError(getErrorMessage(err, 'Unable to save the public application URL.'));
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="lf-settings-page" aria-labelledby="settings-title">
      <div className="lf-analytics-page-heading">
        <div>
          <p className="lf-analytics-eyebrow">Administration</p>
          <h2 id="settings-title">Application settings</h2>
          <p>Control the public URL used in campaign response and unsubscribe links.</p>
        </div>
      </div>
      {error && <AlertBanner variant="error" message={error} />}
      {success && <AlertBanner variant="success" message={success} />}
      {loading ? (
        <div className="lf-analytics-loading"><LoadingSpinner label="Loading settings…" /></div>
      ) : (
        <div className="lf-card lf-settings-card">
          <h2>Public application URL</h2>
          <p>
            Use the HTTPS origin visitors open in their browser, such as your CloudFront URL.
            LeadFlow stores this value and uses it for future campaign email links. It does not
            read request Host headers or expose credentials.
          </p>
          <form className="lf-settings-form" onSubmit={save}>
            <label htmlFor="public-app-url">Public URL</label>
            <input
              id="public-app-url"
              name="url"
              type="url"
              inputMode="url"
              autoComplete="url"
              placeholder="https://your-demo.cloudfront.net"
              value={url}
              onChange={(event) => setUrl(event.target.value)}
              required
              maxLength={2048}
              disabled={saving}
            />
            <p>Enter only the origin: no path, query string, or fragment. Production requires HTTPS.</p>
            <div className="lf-settings-form-actions">
              <button className="lf-btn lf-btn-primary" type="submit" disabled={saving || !url.trim()}>
                {saving ? 'Saving…' : 'Save public URL'}
              </button>
            </div>
          </form>
        </div>
      )}
    </section>
  );
}
