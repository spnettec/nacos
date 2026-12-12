import { describe, expect, it } from 'vitest';
import fs from 'fs';
import path from 'path';

const SOURCE = fs.readFileSync(
  path.resolve(__dirname, '../index.tsx'),
  'utf-8',
);

const DETAIL_SOURCE = fs.readFileSync(
  path.resolve(__dirname, '../../agentSpecDetail/index.tsx'),
  'utf-8',
);

describe('AgentSpec editor basic info dialog source', () => {
  it('saves the description and persists changed draft labels', () => {
    expect(SOURCE).toContain("const [labels, setLabels] = useState<Record<string, string>>({});");
    expect(SOURCE).toContain("const [description, setDescription] = useState('');");
    expect(SOURCE).toContain('syncManifestDescription');
    expect(SOURCE).toContain('<Textarea');
    expect(SOURCE).toContain("placeholder={t('agentSpec.descriptionPlaceholder')}");
    expect(SOURCE).toContain('setDescription(trimmedDescription);');
    expect(SOURCE).toContain('content: syncManifestDescription(manifestFile.content, trimmedDescription),');
    expect(SOURCE).toContain('if (JSON.stringify(labels) !== JSON.stringify(savedLabels)) {');
    expect(SOURCE).toContain('await agentSpecApi.updateLabels({');
  });

  it('opens the saved draft details for explicit submission', () => {
    expect(SOURCE).toContain("const [draftVersion, setDraftVersion] = useState('');");
    expect(SOURCE).toContain('const persistDraft = useCallback(async (showSaveToast = true) => {');
    expect(SOURCE).toContain('description,');
    expect(SOURCE).toContain('content: syncManifestDescription(manifestFile.content, description),');
    expect(SOURCE).toContain('const result = await persistDraft(true);');
    expect(SOURCE).toContain('encodeURIComponent(result.name)');
    expect(DETAIL_SOURCE).toContain('onClick={() => handleSubmit(selectedVersion)}');
    expect(DETAIL_SOURCE).toContain('await agentSpecApi.submit({ namespaceId, agentSpecName, version });');
  });

  it('keeps description state in sync with manifest.json edits', () => {
    expect(SOURCE).toContain('const nextDescription = getAgentSpecDescription(newValue);');
    expect(SOURCE).toContain('setDescription(nextDescription);');
    expect(SOURCE).toContain('setDraftDescription(nextDescription);');
  });
});
