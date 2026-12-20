package main

import (
	"context"
	"github.com/III85III/ONYX/core/internal/allocation"
	"github.com/III85III/ONYX/core/internal/config"
	"github.com/III85III/ONYX/core/internal/fxa"
	"github.com/III85III/ONYX/core/internal/service"
	"net/http"
	"time"
)

func ensureAllocatedAccount(paths service.DataPaths) error {
	cfg, err := service.LoadConfig(paths, false)
	if err != nil {
		return err
	}
	store, _, err := service.OpenAccounts(paths, &cfg)
	if err != nil {
		return err
	}
	existing, err := store.List()
	if err != nil {
		return err
	}
	// Preserve personal, disabled and exhausted accounts too. Allocation is
	// for an empty installation, not a mechanism to replace a service quota.
	if len(existing) > 0 {
		return nil
	}
	credential, err := allocation.Credential(paths.Dir)
	if err != nil {
		return err
	}
	ctx, cancel := context.WithTimeout(context.Background(), 25*time.Second)
	defer cancel()
	account, err := allocation.Fetch(ctx, allocation.Endpoint, credential, &http.Client{Timeout: 25 * time.Second})
	if err != nil {
		return err
	}
	if _, _, err = store.Add(account.Email, &fxa.SavedTokens{RefreshToken: account.RefreshToken}, time.Now()); err != nil {
		return err
	}
	list, err := store.List()
	if err != nil {
		return err
	}
	if _, changed := service.ReconcileAccountOrder(&cfg, list); changed {
		return config.Save(paths.Config, cfg)
	}
	return nil
}
