"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import type { CreateStrategyRequest, StrategyCondition, StrategyRule } from "@/types/strategy";
import { useCreateStrategy } from "@/hooks/use-strategies";
import { RuleCard } from "@/components/strategies/rule-card";
import { ConditionRow } from "@/components/strategies/condition-row";
import { toErrorMessage } from "@/lib/utils/errors";
import { needsPeriod } from "@/lib/utils/strategy";

function createDefaultCondition(action: "BUY" | "SELL" = "BUY"): StrategyCondition {
  // Classic RSI mean reversion: buy when oversold, sell when overbought.
  return {
    indicatorA: "RSI",
    indicatorAParams: { period: "14" },
    operator: action === "BUY" ? "LESS_THAN" : "GREATER_THAN",
    indicatorBType: "VALUE",
    indicatorBValue: action === "BUY" ? "30" : "70",
    indicatorBParams: {},
  };
}

function createDefaultRule(action: "BUY" | "SELL"): StrategyRule {
  return {
    action,
    conditions: [createDefaultCondition(action)],
  };
}

function normalizeCondition(condition: StrategyCondition): StrategyCondition {
  const indicatorA = condition.indicatorA;
  const indicatorBType = condition.indicatorBType;

  const normalized: StrategyCondition = {
    indicatorA,
    indicatorAParams: needsPeriod(indicatorA)
      ? { period: condition.indicatorAParams?.period?.trim() || "14" }
      : {},
    operator: condition.operator,
    indicatorBType,
    indicatorBValue: condition.indicatorBValue?.trim() || "",
    indicatorBParams: {},
  };

  if (indicatorBType === "VALUE") {
    normalized.indicatorBValue = condition.indicatorBValue?.trim() || "";
    normalized.indicatorBParams = {};
    return normalized;
  }

  // INDICATOR mode
  const indicatorB = condition.indicatorBValue?.trim() || "PRICE";
  normalized.indicatorBValue = indicatorB;
  normalized.indicatorBParams = needsPeriod(indicatorB)
    ? { period: condition.indicatorBParams?.period?.trim() || "14" }
    : {};

  return normalized;
}

function normalizePayload(payload: CreateStrategyRequest): CreateStrategyRequest {
  return {
    name: payload.name.trim(),
    description: payload.description?.trim() || "",
    rules: payload.rules
      .map((rule) => ({
        action: rule.action,
        conditions: rule.conditions
          .map(normalizeCondition)
          .filter((condition) => {
            if (!condition.indicatorA) return false;
            if (!condition.operator) return false;
            if (!condition.indicatorBType) return false;
            if (!condition.indicatorBValue) return false;
            return true;
          }),
      }))
      .filter((rule) => rule.conditions.length > 0),
  };
}

function isValidPeriod(value: string | undefined) {
  if (!value || !/^\d+$/.test(value.trim())) return false;
  const period = Number(value);
  return period >= 1 && period <= 500;
}

function validatePayload(payload: CreateStrategyRequest) {
  if (!payload.name.trim()) return "Strategy name is required";
  if (payload.name.trim().length < 3) return "Strategy name must be at least 3 characters";
  if (payload.name.trim().length > 100) return "Strategy name must be at most 100 characters";
  if ((payload.description ?? "").length > 500) return "Description must be at most 500 characters";
  if (payload.rules.length === 0) return "At least one rule is required";
  if (!payload.rules.some((rule) => rule.action === "BUY")) return "At least one BUY rule is required";

  for (const rule of payload.rules) {
    if (!rule.conditions.length) return `Rule ${rule.action} must contain at least one condition`;

    for (const condition of rule.conditions) {
      if (!condition.indicatorBValue) return "Every condition needs a comparison value";

      if (needsPeriod(condition.indicatorA) && !isValidPeriod(condition.indicatorAParams?.period)) {
        return `${condition.indicatorA} period must be a whole number between 1 and 500`;
      }

      if (condition.indicatorBType === "VALUE" && !Number.isFinite(Number(condition.indicatorBValue))) {
        return `"${condition.indicatorBValue}" is not a number`;
      }

      if (
        condition.indicatorBType === "INDICATOR" &&
        needsPeriod(condition.indicatorBValue) &&
        !isValidPeriod(condition.indicatorBParams?.period)
      ) {
        return `${condition.indicatorBValue} period must be a whole number between 1 and 500`;
      }
    }
  }

  return null;
}

export function StrategyBuilder() {
  const router = useRouter();
  const mutation = useCreateStrategy();
  const [form, setForm] = useState<CreateStrategyRequest>({
    name: "",
    description: "",
    rules: [createDefaultRule("BUY"), createDefaultRule("SELL")],
  });

  function updateRule(ruleIndex: number, next: StrategyRule) {
    setForm((current) => ({
      ...current,
      rules: current.rules.map((rule, index) => (index === ruleIndex ? next : rule)),
    }));
  }

  function removeRule(ruleIndex: number) {
    setForm((current) => ({
      ...current,
      rules: current.rules.filter((_, index) => index !== ruleIndex),
    }));
  }

  function addRule(action: "BUY" | "SELL") {
    setForm((current) => ({
      ...current,
      rules: [...current.rules, createDefaultRule(action)],
    }));
  }

  function addCondition(ruleIndex: number) {
    setForm((current) => ({
      ...current,
      rules: current.rules.map((rule, index) =>
        index === ruleIndex ? { ...rule, conditions: [...rule.conditions, createDefaultCondition(rule.action)] } : rule,
      ),
    }));
  }

  const normalizedForm = normalizePayload(form);
  const validationMessage = validatePayload(normalizedForm);

  return (
    <div className="space-y-6">
      <div className="panel p-5">
        <div className="grid gap-4 md:grid-cols-2">
          <div>
            <label className="field-label">Strategy name</label>
            <input
              className="field-input"
              value={form.name}
              onChange={(e) => setForm((current) => ({ ...current, name: e.target.value }))}
            />
          </div>
          <div>
            <label className="field-label">Description</label>
            <input
              className="field-input"
              value={form.description ?? ""}
              onChange={(e) => setForm((current) => ({ ...current, description: e.target.value }))}
            />
          </div>
        </div>
      </div>

      <div className="flex flex-wrap gap-3">
        <button className="secondary-btn" type="button" onClick={() => addRule("BUY")}>
          Add BUY rule
        </button>
        <button className="secondary-btn" type="button" onClick={() => addRule("SELL")}>
          Add SELL rule
        </button>
      </div>

      {form.rules.map((rule, ruleIndex) => (
        <RuleCard key={`${rule.action}-${ruleIndex}`} title={`Rule ${ruleIndex + 1} · ${rule.action}`} onRemove={() => removeRule(ruleIndex)}>
          <div>
            <label className="field-label">Rule action</label>
            <select
              className="field-input max-w-xs"
              value={rule.action}
              onChange={(e) => updateRule(ruleIndex, { ...rule, action: e.target.value as StrategyRule["action"] })}
            >
              <option value="BUY">BUY</option>
              <option value="SELL">SELL</option>
            </select>
          </div>

          {rule.conditions.map((condition, conditionIndex) => (
            <ConditionRow
              key={`${ruleIndex}-${conditionIndex}`}
              condition={condition}
              onChange={(next) =>
                updateRule(ruleIndex, {
                  ...rule,
                  conditions: rule.conditions.map((currentCondition, index) =>
                    index === conditionIndex ? next : currentCondition,
                  ),
                })
              }
              onRemove={() =>
                updateRule(ruleIndex, {
                  ...rule,
                  conditions: rule.conditions.filter((_, index) => index !== conditionIndex),
                })
              }
            />
          ))}

          <button className="secondary-btn" type="button" onClick={() => addCondition(ruleIndex)}>
            Add condition
          </button>
        </RuleCard>
      ))}

      <div className="panel-alt p-4 text-sm text-muted">
        Conditions inside a rule must <span className="text-slate-200">all</span> hold; if you add several rules with the same
        action, <span className="text-slate-200">any</span> of them can trigger it. A position is opened when a BUY rule fires and
        closed when a SELL rule fires. Without a SELL rule, backtests close the position on the last day.
      </div>

      {validationMessage ? <p className="text-sm text-red-300">{validationMessage}</p> : null}
      {mutation.isError ? <p className="text-sm text-red-300">{toErrorMessage(mutation.error)}</p> : null}

      <div className="flex gap-3">
        <button
          className="primary-btn"
          type="button"
          disabled={Boolean(validationMessage) || mutation.isPending}
          onClick={() =>
            mutation.mutate(normalizedForm, {
              onSuccess: () => router.push("/strategies"),
            })
          }
        >
          {mutation.isPending ? "Saving strategy..." : "Save strategy"}
        </button>
      </div>
    </div>
  );
}