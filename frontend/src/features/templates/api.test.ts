import { beforeEach, describe, expect, it, vi } from 'vitest';

const { post } = vi.hoisted(() => ({ post: vi.fn() }));
vi.mock('../../lib/apiClient', () => ({ apiClient: { post } }));

import { templatesApi } from './api';

describe('templatesApi draft preview', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    post.mockResolvedValue({ data: new Blob(['%PDF']) });
  });

  it('posts the draft body to the authenticated no-id preview route', async () => {
    const controller = new AbortController();
    const input = {
      html: '<h1>{{number}}</h1>',
      css: 'h1 {}',
      data: { number: 'DRAFT-1' },
    };

    await templatesApi.previewDraft(input, controller.signal);

    expect(post).toHaveBeenCalledWith('/templates/preview/pdf', input, {
      responseType: 'blob',
      signal: controller.signal,
    });
  });
});
